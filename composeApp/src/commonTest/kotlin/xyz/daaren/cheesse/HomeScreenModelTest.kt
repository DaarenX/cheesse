package xyz.daaren.cheesse

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.ConnectionCloseReason
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.ui.menu.HomeScreenModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// screenModelScope runs on Voyager's platform dispatcher, which setMain does not replace on Wasm.
// Tests therefore wait for a UI state instead of expecting it right after a call.
@OptIn(ExperimentalCoroutinesApi::class)
class HomeScreenModelTest {
    private val connection = FakeGameSessionConnection()
    private val server = FakeChessServerService(connection)
    private val screenModel by lazy { HomeScreenModel(server) }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `connection failure while waiting for opponent shows error and leaves lobby`() =
        runTest {
            connection.state.value = ConnectionState.Closed(ConnectionCloseReason.REJECTED)

            screenModel.createGame(GameColorPreference.RANDOM)

            val state = screenModel.uiState.first { it.errorMessage != null }
            assertEquals("Lost connection while waiting for opponent", state.errorMessage)
            assertNull(state.waitingLobby)
            assertFalse(state.isLoading)
        }

    @Test
    fun `failing to connect leaves the loading state with an error`() =
        runTest {
            server.connecting = CompletableDeferred<Unit>().apply { completeExceptionally(IllegalStateException("No route")) }

            screenModel.joinGame("join")

            val state = screenModel.uiState.first { it.errorMessage != null }
            assertEquals("No route", state.errorMessage)
            assertFalse(state.isLoading)
        }

    @Test
    fun `the selected time control is requested`() =
        runTest {
            val blitz = TimeControl(initialMs = 180_000, incrementMs = 2_000)

            screenModel.createGame(GameColorPreference.RANDOM, blitz)

            screenModel.uiState.first { it.waitingLobby != null }
            assertEquals(blitz, server.requestedTimeControl)
        }

    @Test
    fun `the lobby shows that it is reconnecting`() =
        runTest {
            openLobby()

            connection.state.value = ConnectionState.Reconnecting
            screenModel.uiState.first { it.waitingLobby?.isReconnecting == true }

            connection.state.value = ConnectionState.Connected
            screenModel.uiState.first { it.waitingLobby?.isReconnecting == false }
        }

    @Test
    fun `cancelling a lobby closes the connection`() =
        runTest {
            openLobby()

            screenModel.cancelWaiting()

            assertTrue(connection.isClosed)
            assertNull(screenModel.uiState.value.waitingLobby)
        }

    @Test
    fun `cancelling after joining closes the connection`() =
        runTest {
            screenModel.joinGame("join")
            screenModel.uiState.first { it.isLoading }
            settle()

            screenModel.cancelWaiting()

            assertTrue(connection.isClosed)
            assertFalse(screenModel.uiState.value.isLoading)
        }

    @Test
    fun `cancelling during the request closes the connection once it is open`() =
        runTest {
            server.connecting = CompletableDeferred()
            screenModel.createGame(GameColorPreference.RANDOM)
            screenModel.uiState.first { it.isLoading }
            settle()

            screenModel.cancelWaiting()
            server.connecting.complete(Unit)
            settle()

            assertTrue(connection.isClosed)
            assertNull(screenModel.uiState.value.waitingLobby)
        }

    @Test
    fun `leaving the menu closes a waiting connection`() =
        runTest {
            openLobby()

            screenModel.onDispose()

            assertTrue(connection.isClosed)
        }

    @Test
    fun `a started game keeps its connection when the menu is disposed`() =
        runTest(UnconfinedTestDispatcher()) {
            val started = async { screenModel.gameStartEvents.first() }
            openLobby()
            connection.receive(ServerMessage.GameStart)
            started.await()

            screenModel.cancelWaiting()
            screenModel.onDispose()

            assertFalse(connection.isClosed)
        }

    private suspend fun openLobby() {
        screenModel.createGame(GameColorPreference.RANDOM)
        screenModel.uiState.first { it.waitingLobby != null }
    }

    /** Lets coroutines on the real dispatchers run until they wait. */
    private suspend fun settle() = withContext(Dispatchers.Default) { delay(100) }
}
