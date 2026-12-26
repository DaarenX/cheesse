package xyz.daaren.cheesse.data

import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage

/** Keeps a player connected: opens a new socket whenever the current one drops, until [close] or a rejection. */
class ReconnectingGameConnection(
    private val connector: GameSocketConnector,
    private val scope: CoroutineScope,
    private val backoff: ReconnectBackoff = ReconnectBackoff(),
) : GameSessionConnection {
    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Connecting)
    override val state = _state.asStateFlow()

    private val inbox = Channel<ServerMessage>(Channel.UNLIMITED)
    override val messages = inbox.receiveAsFlow()

    /** Belongs to the open socket and is discarded with it, so nothing is delivered late. */
    private val outbox = MutableStateFlow<SendChannel<ClientMessage>?>(null)
    private val firstAttempt = CompletableDeferred<Unit>()
    private var job: Job? = null

    /** Waits for the first connection. Throws if that fails, because retrying silently would hide a wrong server URL. */
    suspend fun open() {
        job = scope.launch { stayConnected() }
        try {
            firstAttempt.await()
        } catch (exception: CancellationException) {
            close()
            throw exception
        }
    }

    override fun send(message: ClientMessage): Boolean = outbox.value?.trySend(message)?.isSuccess ?: false

    override fun close() {
        moveTo(ConnectionState.Closed(ConnectionCloseReason.LEFT))
        // Ending the outbox lets an open socket say goodbye. Without one, the current attempt or delay is cancelled.
        outbox.value?.close() ?: job?.cancel()
    }

    private suspend fun stayConnected() {
        var failures = 0
        while (true) {
            val attempt = attemptConnection()
            if (attempt.closeCode == POLICY_VIOLATION) moveTo(ConnectionState.Closed(ConnectionCloseReason.REJECTED))
            if (_state.value is ConnectionState.Closed) return
            if (!firstAttempt.isCompleted) {
                firstAttempt.completeExceptionally(attempt.failure ?: IllegalStateException("Could not connect"))
                return
            }
            moveTo(ConnectionState.Reconnecting)
            failures = if (attempt.wasOpen) 1 else failures + 1
            delay(backoff.delayBefore(failures))
        }
    }

    /** Returns when the socket is gone, or could not be opened. */
    private suspend fun attemptConnection(): Attempt {
        val attempt = Attempt()
        try {
            connector.connect { socket ->
                attempt.wasOpen = true
                serve(socket)
                attempt.closeCode = if (_state.value is ConnectionState.Closed) null else socket.closeCode()
            }
        } catch (exception: Exception) {
            // Rethrows our own cancellation. Everything else means that this socket is lost.
            currentCoroutineContext().ensureActive()
            logger.warn("Connection to the game failed: ${exception.message}")
            attempt.failure = exception
        }
        return attempt
    }

    private suspend fun serve(socket: GameSocket) {
        val outgoing = Channel<ClientMessage>(Channel.UNLIMITED)
        outbox.value = outgoing
        moveTo(ConnectionState.Connected)
        firstAttempt.complete(Unit)
        try {
            coroutineScope {
                val receiver =
                    launch {
                        socket.incoming.collect { inbox.send(it) }
                        outgoing.close()
                    }
                for (message in outgoing) socket.send(message)
                receiver.cancel()
            }
        } finally {
            outbox.value = null
        }
    }

    /** [ConnectionState.Closed] is final. */
    private fun moveTo(next: ConnectionState) = _state.update { if (it is ConnectionState.Closed) it else next }

    private class Attempt {
        var wasOpen = false
        var closeCode: Short? = null
        var failure: Exception? = null
    }

    private companion object {
        const val POLICY_VIOLATION: Short = 1008
    }
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.data.ReconnectingGameConnection")
