package xyz.daaren.cheesse.data

import kotlinx.coroutines.flow.Flow
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage

/** The connection of one player to one online game. */
interface GameSessionConnection {
    /** Every message since the connection was opened, buffered until it is collected. Has a single collector. */
    val messages: Flow<ServerMessage>

    fun send(message: ClientMessage)

    /** Ends the connection with a normal close (1000). Closing again has no effect. */
    fun close()
}

sealed interface ConnectionState {
    data object Connected : ConnectionState

    data object Closed : ConnectionState
}
