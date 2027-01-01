package xyz.daaren.cheesse

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import xyz.daaren.cheesse.data.ChessServerServiceImpl
import xyz.daaren.cheesse.data.settings.InMemorySettingsRepository
import xyz.daaren.cheesse.ui.menu.HomeScreenModel
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** Talks to a real HTTP server that answers every request with [status]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChessServerServiceTest {
    private var status = 200
    private val requests = mutableListOf<String>()
    private val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val url = "http://127.0.0.1:${http.address.port}"

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        http.createContext("/") { exchange ->
            requests += exchange.requestURI.path
            val body = """{"gameId":1,"playerId":2,"playerToken":"player","color":"BLACK"}""".encodeToByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        http.start()
    }

    @AfterTest
    fun tearDown() {
        http.stop(0)
        Dispatchers.resetMain()
    }

    @Test
    fun `the first request already uses the saved server`() =
        runBlocking {
            val service = ChessServerServiceImpl(InMemorySettingsRepository(url))

            assertEquals(1, service.joinGame("token").gameId)

            assertEquals(listOf("/games/join"), requests)
            assertEquals(url, service.serverUrl.value)
        }

    @Test
    fun `without a saved server the default is used`() =
        runBlocking {
            assertEquals("http://127.0.0.1:8080", ChessServerServiceImpl(InMemorySettingsRepository()).configuredServerUrl())
        }

    @Test
    fun `a new server is used and saved`() =
        runBlocking {
            val settings = InMemorySettingsRepository("http://127.0.0.1:1")
            val service = ChessServerServiceImpl(settings)

            service.updateBaseUrl(url)
            service.joinGame("token")

            assertEquals(url, settings.serverUrl())
        }

    @Test
    fun `an unknown token and a full game are explained`() {
        assertContains(joinError(404), "does not exist")
        assertContains(joinError(409), "two players")
        assertContains(joinError(500), "500")
    }

    private fun joinError(status: Int): String {
        this.status = status
        val screenModel = HomeScreenModel(ChessServerServiceImpl(InMemorySettingsRepository(url)))
        screenModel.joinGame("token")
        return runBlocking { withTimeout(10.seconds) { screenModel.uiState.first { it.errorMessage != null }.errorMessage!! } }
    }
}
