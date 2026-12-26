package xyz.daaren.cheesse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.ui.game.GameScreenModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// The screen model does not run on the test dispatcher on Wasm, so tests wait for its state.
@OptIn(ExperimentalCoroutinesApi::class)
class ResignTest {
    private val connection = FakeGameSessionConnection()
    private val snapshot = ServerMessage.Snapshot(DEFAULT_FEN, emptyList(), opponentConnected = true)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `resigning ends the game as soon as the server confirms it`() =
        runTest {
            val model = onlineGame()
            connection.receive(snapshot)
            model.gameState.first { it.canResign }

            model.resign()

            assertEquals<List<ClientMessage>>(listOf(ClientMessage.Resign), connection.sent)
            assertEquals(null, model.gameState.value.outcome)
            val outcome = GameOutcome(PlayerColor.BLACK, GameEndReason.RESIGNATION)
            connection.receive(ServerMessage.GameEnded(outcome))

            val state = model.gameState.first { it.outcome != null }
            assertEquals(outcome, state.outcome)
            assertTrue(state.legalMoves.isEmpty())
            assertFalse(state.canResign)
        }

    @Test
    fun `resigning needs a server that sent a snapshot`() =
        runTest {
            val model = onlineGame()

            model.resign()

            assertFalse(model.gameState.value.canResign)
            assertTrue(connection.sent.isEmpty())
            connection.receive(snapshot)
            model.gameState.first { it.canResign }
        }

    @Test
    fun `resigning needs a connection`() =
        runTest {
            val model = onlineGame()
            connection.receive(snapshot)
            model.gameState.first { it.canResign }

            connection.state.value = ConnectionState.Reconnecting

            assertFalse(model.gameState.first { it.connection == ConnectionState.Reconnecting }.canResign)
        }

    @Test
    fun `local games cannot be resigned`() {
        assertFalse(GameScreenModel(OfflineGameSession()).gameState.value.canResign)
    }

    private fun TestScope.onlineGame() =
        GameScreenModel(
            MultiplayerGameSession(PlayerColor.WHITE, connection, CoroutineScope(UnconfinedTestDispatcher(testScheduler))),
        )
}
