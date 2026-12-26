package xyz.daaren.cheesse

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.GameSocket
import xyz.daaren.cheesse.data.GameSocketConnector

/** One open socket whose server side is played by the test. */
class FakeGameSocket : GameSocket {
    private val messages = Channel<ServerMessage>(Channel.UNLIMITED)
    private var code: Short? = null

    override val incoming = messages.receiveAsFlow()
    val sent = mutableListOf<ClientMessage>()
    var isReleased = false

    override suspend fun send(message: ClientMessage) {
        sent.add(message)
    }

    override suspend fun closeCode(): Short? = code

    fun receive(message: ServerMessage) {
        messages.trySend(message)
    }

    fun drop(closeCode: Short? = null) {
        code = closeCode
        messages.close()
    }
}

/** Attempts fail until [isReachable] is set. */
class FakeGameSocketConnector : GameSocketConnector {
    var isReachable = true
    var onAttempt: () -> Unit = {}
    var attempts = 0
        private set
    val sockets = mutableListOf<FakeGameSocket>()

    override suspend fun connect(block: suspend (GameSocket) -> Unit) {
        attempts++
        onAttempt()
        check(isReachable) { "Server not reachable" }
        val socket = FakeGameSocket().also { sockets.add(it) }
        try {
            block(socket)
        } finally {
            socket.isReleased = true
        }
    }
}
