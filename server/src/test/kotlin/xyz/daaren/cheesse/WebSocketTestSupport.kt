package xyz.daaren.cheesse

import kotlinx.serialization.json.Json
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val TIMEOUT_SECONDS = 5L
private val httpClient = HttpClient.newHttpClient()

/** A connected player. Collects every message, so tests can check their order. */
class TestSocket private constructor(
    private val webSocket: WebSocket,
    private val listener: CollectingListener,
) {
    fun sendMove(moveUci: String) = send(ClientMessage.Move(moveUci))

    fun send(message: ClientMessage) = sendText(Json.encodeToString<ClientMessage>(message))

    fun sendText(payload: String) {
        webSocket.sendText(payload, true).get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    fun nextText(): String = assertNotNull(listener.messages.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS), "No message received")

    fun next(): ServerMessage = Json.decodeFromString<ServerMessage>(nextText())

    /** Skips messages until one of type [T] arrives. */
    inline fun <reified T : ServerMessage> await(): T = generateSequence { next() }.first { it is T } as T

    inline fun <reified T : ServerMessage> expect(): T = assertIs<T>(next())

    fun expectNothing(millis: Long = 300) = assertNull(listener.messages.poll(millis, TimeUnit.MILLISECONDS))

    fun awaitCloseCode(): Int = listener.closeCode.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)

    fun close() {
        webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "").get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    fun abort() = webSocket.abort()

    companion object {
        fun open(
            port: Int,
            path: String,
            listener: CollectingListener = CollectingListener(),
        ): TestSocket {
            val uri = URI.create("ws://localhost:$port/ws/game-session/$path")
            val webSocket = httpClient.newWebSocketBuilder().buildAsync(uri, listener).get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            return TestSocket(webSocket, listener)
        }
    }
}

data class ConnectedPlayers(
    val white: TestSocket,
    val black: TestSocket,
) {
    fun forEach(action: (TestSocket) -> Unit) = listOf(white, black).forEach(action)

    /** Plays [moves] alternately, starting with white, and checks that both players receive nothing but each move. */
    fun play(vararg moves: String) {
        moves.forEachIndexed { index, move ->
            (if (index % 2 == 0) white else black).sendMove(move)
            forEach { assertEquals(move, it.expect<ServerMessage.Move>().movesUci.last()) }
        }
    }
}

class CollectingListener(
    private val isReading: Boolean = true,
) : WebSocket.Listener {
    val messages = LinkedBlockingQueue<String>()
    val closeCode = CompletableFuture<Int>()
    private val buffer = StringBuilder()

    override fun onOpen(webSocket: WebSocket) {
        if (isReading) webSocket.request(1)
    }

    override fun onText(
        webSocket: WebSocket,
        data: CharSequence,
        last: Boolean,
    ) = null.also {
        buffer.append(data)
        if (last) {
            messages.add(buffer.toString())
            buffer.clear()
        }
        webSocket.request(1)
    }

    override fun onClose(
        webSocket: WebSocket,
        statusCode: Int,
        reason: String,
    ) = null.also { closeCode.complete(statusCode) }
}
