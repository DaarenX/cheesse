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
import xyz.daaren.cheesse.data.TakebackStatus
import xyz.daaren.cheesse.ui.game.GameScreenModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// The screen model does not run on the test dispatcher on Wasm, so tests wait for its state.
@OptIn(ExperimentalCoroutinesApi::class)
class OnlineTakebackTest {
    private val connection = FakeGameSessionConnection()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the requester waits for the answer and sees the shortened game`() =
        runTest {
            val model = onlineGame(PlayerColor.WHITE, "e2e4", "e7e5")
            model.gameState.first { it.canRequestTakeback }

            model.requestTakeback()

            assertEquals<List<ClientMessage>>(listOf(ClientMessage.RequestTakeback), connection.sent)
            assertFalse(model.awaitStatus(TakebackStatus.REQUESTED).canRequestTakeback)

            connection.receive(ServerMessage.TakebackRequested(PlayerColor.WHITE))
            connection.receive(ServerMessage.TakebackResolved(accepted = true))
            connection.receive(ServerMessage.Move("fen", DEFAULT_FEN, emptyList()))

            val state = model.gameState.first { it.history.latestPly == 0 }
            assertEquals(TakebackStatus.ACCEPTED, state.takeback)
            assertFalse(state.canRequestTakeback)
        }

    @Test
    fun `the requester sees a refusal and can ask again`() =
        runTest {
            val model = onlineGame(PlayerColor.WHITE, "e2e4")
            model.gameState.first { it.canRequestTakeback }
            model.requestTakeback()

            connection.receive(ServerMessage.TakebackResolved(accepted = false))

            assertTrue(model.awaitStatus(TakebackStatus.DECLINED).canRequestTakeback)
        }

    @Test
    fun `an error answers a pending request`() =
        runTest {
            val model = onlineGame(PlayerColor.WHITE, "e2e4")
            model.gameState.first { it.canRequestTakeback }
            model.requestTakeback()

            connection.receive(ServerMessage.Error("The app of your opponent does not support takebacks"))

            model.awaitStatus(TakebackStatus.UNAVAILABLE)
        }

    @Test
    fun `the opponent is asked and can answer`() =
        runTest {
            listOf(true, false).forEach { accept ->
                connection.sent.clear()
                val model = onlineGame(PlayerColor.BLACK, "e2e4")
                connection.receive(ServerMessage.TakebackRequested(PlayerColor.WHITE))
                val asked = model.awaitStatus(TakebackStatus.OFFERED)
                assertTrue(asked.legalMoves.isNotEmpty())
                assertFalse(asked.canRequestTakeback)

                model.answerTakeback(accept)

                assertEquals<List<ClientMessage>>(listOf(ClientMessage.RespondTakeback(accept)), connection.sent)
                connection.receive(ServerMessage.TakebackResolved(accept))
                model.awaitStatus(TakebackStatus.NONE)
                model.onDispose()
            }
        }

    @Test
    fun `the end of the game and a reconnect end the request`() =
        runTest {
            val model = onlineGame(PlayerColor.BLACK, "e2e4")
            connection.receive(ServerMessage.TakebackRequested(PlayerColor.WHITE))
            model.awaitStatus(TakebackStatus.OFFERED)
            connection.receive(ServerMessage.Snapshot(DEFAULT_FEN, listOf("e2e4")))
            model.awaitStatus(TakebackStatus.NONE)

            connection.receive(ServerMessage.TakebackRequested(PlayerColor.WHITE))
            model.awaitStatus(TakebackStatus.OFFERED)
            connection.receive(ServerMessage.GameEnded(GameOutcome(PlayerColor.WHITE, GameEndReason.RESIGNATION)))
            model.awaitStatus(TakebackStatus.NONE)
        }

    @Test
    fun `a request needs an own move and both players`() =
        runTest {
            val model = onlineGame(PlayerColor.BLACK, "e2e4")
            assertFalse(model.gameState.first { it.canResign }.canRequestTakeback)

            connection.receive(ServerMessage.Move("fen", DEFAULT_FEN, listOf("e2e4", "e7e5")))
            model.gameState.first { it.canRequestTakeback }

            connection.receive(ServerMessage.PlayerPresence(PlayerColor.WHITE, connected = false))
            assertFalse(model.gameState.first { !it.opponent.isConnected }.canRequestTakeback)
            connection.receive(ServerMessage.PlayerPresence(PlayerColor.WHITE, connected = true))
            model.gameState.first { it.canRequestTakeback }

            connection.state.value = ConnectionState.Reconnecting
            assertFalse(model.gameState.first { it.connection == ConnectionState.Reconnecting }.canRequestTakeback)
        }

    @Test
    fun `local games need no permission`() {
        val model = GameScreenModel(OfflineGameSession()).apply { makeMove("e2e4") }

        assertFalse(model.gameState.value.canRequestTakeback)
        assertTrue(model.gameState.value.canUndo)
    }

    private suspend fun GameScreenModel.awaitStatus(status: TakebackStatus) = gameState.first { it.takeback == status }

    private fun TestScope.onlineGame(
        color: PlayerColor,
        vararg moves: String,
    ): GameScreenModel {
        connection.receive(ServerMessage.Snapshot(DEFAULT_FEN, moves.toList(), opponentConnected = true))
        return GameScreenModel(MultiplayerGameSession(color, connection, CoroutineScope(UnconfinedTestDispatcher(testScheduler))))
    }
}
