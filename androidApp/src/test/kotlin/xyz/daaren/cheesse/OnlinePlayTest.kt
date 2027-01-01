package xyz.daaren.cheesse

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.WebSocketListener
import xyz.daaren.cheesse.data.ChessServerServiceImpl
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.settings.InMemorySettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** Runs with the HTTP engine of the Android app, which is chosen by the dependencies of this module. */
class OnlinePlayTest {
    @Test
    fun `the app can open the WebSocket of a game`() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().webSocketUpgrade(object : WebSocketListener() {}).build())
            server.start()
            val service = ChessServerServiceImpl(InMemorySettingsRepository("http://127.0.0.1:${server.port}"))

            val connection = runBlocking { withTimeout(10.seconds) { service.connectToGameSession(1, "token") } }

            assertEquals(ConnectionState.Connected, connection.state.value)
            connection.close()
        }
    }
}
