package xyz.daaren.cheesse

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.GameSessionConnection

/** A connection whose server side is played by the test. */
class FakeGameSessionConnection : GameSessionConnection {
    private val incoming = Channel<ServerMessage>(Channel.UNLIMITED)
    override val messages = incoming.receiveAsFlow()

    val sent = mutableListOf<ClientMessage>()
    var isClosed = false
        private set

    override fun send(message: ClientMessage) {
        sent.add(message)
    }

    override fun close() {
        isClosed = true
    }

    fun receive(message: ServerMessage) {
        incoming.trySend(message)
    }

    fun fail(cause: Throwable) {
        incoming.close(cause)
    }
}
