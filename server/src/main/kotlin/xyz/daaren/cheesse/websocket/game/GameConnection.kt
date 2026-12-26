package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow
import org.springframework.web.reactive.socket.CloseStatus
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.AuthenticatedParticipant
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration
import kotlin.time.TimeSource

/** What the writer of a socket has to send. */
sealed interface OutboundFrame {
    data class Message(
        val message: ServerMessage,
    ) : OutboundFrame

    data object Ping : OutboundFrame
}

/**
 * One WebSocket of a player. All messages go through a single queue that is drained by a single writer,
 * so any thread may [send] or [close] at any time: the channel accepts concurrent calls and keeps their order.
 */
class GameConnection(
    val sessionId: String,
    val participant: AuthenticatedParticipant,
    val protocolVersion: Int,
) {
    private val queue = Channel<OutboundFrame>(Channel.UNLIMITED)
    private val requestedCloseStatus = AtomicReference<CloseStatus>()

    @Volatile
    private var lastActivity = TimeSource.Monotonic.markNow()

    val gameId: Long = participant.gameId

    /** Completes after [close], once all earlier messages are delivered. Can only be collected once. */
    val outbound: Flow<OutboundFrame> = queue.consumeAsFlow()

    val closeStatus: CloseStatus get() = requestedCloseStatus.get() ?: CloseStatus.NORMAL

    /** How long the client has been silent. */
    val idleTime: Duration get() = lastActivity.elapsedNow()

    /** Any frame counts, including the answer to a [ping]. */
    fun noteActivity() {
        lastActivity = TimeSource.Monotonic.markNow()
    }

    fun ping() {
        queue.trySend(OutboundFrame.Ping)
    }

    /** Does nothing if the client's protocol version does not know [message], or if the connection is closed. */
    fun send(message: ServerMessage) {
        if (message.minimumProtocolVersion <= protocolVersion) queue.trySend(OutboundFrame.Message(message))
    }

    /** Only the first call determines the close status. */
    fun close(status: CloseStatus) {
        requestedCloseStatus.compareAndSet(null, status)
        queue.close()
    }
}

/** Exhaustive on purpose: every new message type has to declare the version that introduced it. */
private val ServerMessage.minimumProtocolVersion: Int
    get() =
        when (this) {
            is ServerMessage.Move, is ServerMessage.Error, ServerMessage.GameStart -> 1
            is ServerMessage.Snapshot, is ServerMessage.GameEnded, is ServerMessage.PlayerPresence, ServerMessage.Unknown -> 2
            is ServerMessage.TakebackRequested, is ServerMessage.TakebackResolved -> 2
        }
