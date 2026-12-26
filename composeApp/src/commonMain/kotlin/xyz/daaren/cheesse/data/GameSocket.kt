package xyz.daaren.cheesse.data

import kotlinx.coroutines.flow.Flow
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage

/** One open WebSocket. */
interface GameSocket {
    /** Completes when the socket is closed. */
    val incoming: Flow<ServerMessage>

    suspend fun send(message: ClientMessage)

    /** Why the server closed the socket, or null if it vanished without a reason. Only call this after [incoming] completed. */
    suspend fun closeCode(): Short?
}

fun interface GameSocketConnector {
    /** Opens a socket for the duration of [block] and then closes it normally. Throws if it cannot be opened. */
    suspend fun connect(block: suspend (GameSocket) -> Unit)
}
