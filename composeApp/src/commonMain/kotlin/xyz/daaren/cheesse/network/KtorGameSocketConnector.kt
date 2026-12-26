package xyz.daaren.cheesse.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.receiveDeserialized
import io.ktor.client.plugins.websocket.sendSerialized
import io.ktor.client.plugins.websocket.webSocket
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.GameSocket
import xyz.daaren.cheesse.data.GameSocketConnector
import kotlin.time.Duration.Companion.seconds

class KtorGameSocketConnector(
    private val httpClient: HttpClient,
    private val url: String,
) : GameSocketConnector {
    // Ktor closes the socket with 1000 when the block ends or is cancelled.
    override suspend fun connect(block: suspend (GameSocket) -> Unit) = httpClient.webSocket(url) { block(KtorGameSocket(this)) }
}

private class KtorGameSocket(
    private val session: DefaultClientWebSocketSession,
) : GameSocket {
    override val incoming: Flow<ServerMessage> =
        flow {
            while (true) emit(session.receiveOrNull() ?: break)
        }

    override suspend fun send(message: ClientMessage) = session.sendSerialized(message)

    // The timeout covers sockets that break without ever reporting a reason.
    override suspend fun closeCode(): Short? = withTimeoutOrNull(1.seconds) { session.closeReason.await()?.code }
}

private suspend fun DefaultClientWebSocketSession.receiveOrNull(): ServerMessage? =
    try {
        receiveDeserialized<ServerMessage>()
    } catch (_: ClosedReceiveChannelException) {
        null
    }
