package xyz.daaren.cheesse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.data.LobbyInvite
import xyz.daaren.cheesse.ui.menu.HomeScreenModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LobbyLinkJoinTest {
    private val token = "123e4567-e89b-12d3-a456-426614174000"
    private val connection = FakeGameSessionConnection()
    private val server = FakeChessServerService(connection)
    private val screenModel by lazy { HomeScreenModel(server) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a link to the configured server joins at once`() =
        runTest {
            screenModel.joinGame(LobbyInvite(token, "http://localhost").toLink())

            screenModel.uiState.first { it.isLoading }
            connection.awaitJoin()
            assertEquals(listOf("http://localhost" to token), server.joined)
        }

    @Test
    fun `another server is not contacted before the player agrees`() =
        runTest {
            screenModel.joinGame(LobbyInvite(token, "https://other.example").toLink())

            val state = screenModel.uiState.first { it.unknownServer != null }

            assertEquals("https://other.example", state.unknownServer?.server)
            assertFalse(state.isLoading)
            assertTrue(server.joined.isEmpty())
            assertEquals("http://localhost", server.serverUrl.value)
        }

    @Test
    fun `agreeing switches the server and joins`() =
        runTest {
            screenModel.joinGame(LobbyInvite(token, "https://other.example").toLink())
            screenModel.uiState.first { it.unknownServer != null }

            screenModel.answerUnknownServer(join = true)

            screenModel.uiState.first { it.isLoading && it.unknownServer == null }
            connection.awaitJoin()
            assertEquals(listOf("https://other.example" to token), server.joined)
        }

    @Test
    fun `declining keeps the server`() =
        runTest {
            screenModel.joinGame(LobbyInvite(token, "https://other.example").toLink())
            screenModel.uiState.first { it.unknownServer != null }

            screenModel.answerUnknownServer(join = false)

            assertNull(screenModel.uiState.value.unknownServer)
            assertTrue(server.joined.isEmpty())
            assertEquals("http://localhost", server.serverUrl.value)
        }

    @Test
    fun `an invalid link shows an error`() =
        runTest {
            screenModel.joinGame("https://cheesse.daaren.xyz/join#token=$token")

            assertNotNull(screenModel.uiState.first { it.errorMessage != null }.errorMessage)
            assertTrue(server.joined.isEmpty())
        }

    @Test
    fun `opening the own link keeps the lobby open`() =
        runTest {
            server.joinToken = token
            screenModel.createGame(GameColorPreference.RANDOM)
            val lobby = assertNotNull(screenModel.uiState.first { it.waitingLobby != null }.waitingLobby)

            screenModel.joinGame(lobby.invite.toLink())

            val state = screenModel.uiState.first { it.errorMessage != null }
            assertNotNull(state.waitingLobby)
            assertFalse(connection.isClosed)
            assertTrue(server.joined.isEmpty())
        }

    @Test
    fun `the lobby knows whether its link works elsewhere`() =
        runTest {
            screenModel.createGame(GameColorPreference.RANDOM)

            val lobby = screenModel.uiState.first { it.waitingLobby != null }.waitingLobby

            assertEquals("http://localhost", lobby?.invite?.server)
            assertEquals(true, lobby?.isOnlyOnThisDevice)
        }

    private suspend fun FakeGameSessionConnection.awaitJoin() = isOpened.first { it }
}
