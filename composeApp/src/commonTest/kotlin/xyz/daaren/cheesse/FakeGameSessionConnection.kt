package xyz.daaren.cheesse

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSessionConnection

/** A connection whose server side is played by the test. */
class FakeGameSessionConnection : GameSessionConnection {
    private val incoming = Channel<ServerMessage>(Channel.UNLIMITED)
    override val messages = incoming.receiveAsFlow()
    override val state = MutableStateFlow<ConnectionState>(ConnectionState.Connected)

    /** Whether anyone connected with it. */
    val isOpened = MutableStateFlow(false)

    val sent = mutableListOf<ClientMessage>()
    var isClosed = false
        private set

    override fun send(message: ClientMessage): Boolean = state.value == ConnectionState.Connected && sent.add(message)

    override fun close() {
        isClosed = true
    }

    fun receive(message: ServerMessage) {
        incoming.trySend(message)
    }
}
