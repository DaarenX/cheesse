package xyz.daaren.cheesse.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage

/** The connection of one player to one online game. */
interface GameSessionConnection {
    val state: StateFlow<ConnectionState>

    /** Every message since the connection was opened, buffered until it is collected. Has a single collector. */
    val messages: Flow<ServerMessage>

    /** Returns false, and does not keep the message for later, if there is no connection right now. */
    fun send(message: ClientMessage): Boolean

    /** Ends the connection with a normal close (1000). Closing again has no effect. */
    fun close()
}

sealed interface ConnectionState {
    data object Connecting : ConnectionState

    data object Connected : ConnectionState

    data object Reconnecting : ConnectionState

    data class Closed(
        val reason: ConnectionCloseReason,
    ) : ConnectionState
}

enum class ConnectionCloseReason {
    /** The player left the game. */
    LEFT,

    /** The server does not accept the player, because the token is wrong or the game no longer exists. */
    REJECTED,
}
