package xyz.daaren.cheesse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GameSessionTest {
    private val fenAfterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"
    private val connection = FakeGameSessionConnection()

    @Test
    fun `offline game session allows turn for both colors`() {
        val session = OfflineGameSession()
        assertTrue(session.isTurnAllowed(PlayerColor.WHITE))
        assertTrue(session.isTurnAllowed(PlayerColor.BLACK))
    }

    @Test
    fun `offline game session records every move in its history`() {
        val session = OfflineGameSession()
        session.sendMove("e2e4")
        session.sendMove("e7e5")
        assertEquals(ChessGameHistory(movesUci = listOf("e2e4", "e7e5")), session.state.value.history)
    }

    @Test
    fun `multiplayer game session only allows turn for assigned player color`() =
        runTest {
            val session = multiplayerSession()
            assertTrue(session.isTurnAllowed(PlayerColor.WHITE))
            assertFalse(session.isTurnAllowed(PlayerColor.BLACK))
        }

    @Test
    fun `moves from the server replace the history`() =
        runTest {
            val session = multiplayerSession()
            connection.receive(ServerMessage.Move(fen = fenAfterE4, startFen = DEFAULT_FEN, movesUci = listOf("e2e4")))
            assertEquals(ChessGameHistory(DEFAULT_FEN, listOf("e2e4")), session.state.value.history)
        }

    @Test
    fun `history falls back to the FEN when the server sends none`() =
        runTest {
            val session = multiplayerSession()
            connection.receive(ServerMessage.Move(fen = fenAfterE4))
            assertEquals(ChessGameHistory(startFen = fenAfterE4), session.state.value.history)
        }

    @Test
    fun `snapshot restores history and outcome`() =
        runTest {
            val outcome = GameOutcome(PlayerColor.BLACK, GameEndReason.TIMEOUT)
            val session = multiplayerSession()

            connection.receive(ServerMessage.Snapshot(DEFAULT_FEN, listOf("e2e4"), outcome))

            assertEquals(ChessGameHistory(movesUci = listOf("e2e4")), session.state.value.history)
            assertEquals(outcome, session.state.value.outcome)
        }

    @Test
    fun `messages received before anyone observes the session are not lost`() =
        runTest {
            connection.receive(ServerMessage.GameStart)
            connection.receive(ServerMessage.Move(fen = fenAfterE4, startFen = DEFAULT_FEN, movesUci = listOf("e2e4")))
            connection.receive(ServerMessage.GameEnded(GameOutcome(null, GameEndReason.STALEMATE)))
            connection.receive(ServerMessage.Unknown)

            val state = multiplayerSession().state.first()

            assertTrue(state.isStarted)
            assertEquals(listOf("e2e4"), state.history.movesUci)
            assertEquals(GameEndReason.STALEMATE, state.outcome?.reason)
        }

    @Test
    fun `own moves are sent and shown immediately`() =
        runTest {
            val session = multiplayerSession()
            session.sendMove("e2e4")
            assertEquals<List<ClientMessage>>(listOf(ClientMessage.Move("e2e4")), connection.sent)
            assertEquals(listOf("e2e4"), session.state.value.history.movesUci)
        }

    @Test
    fun `closing the session closes the connection`() =
        runTest {
            multiplayerSession().close()
            assertTrue(connection.isClosed)
        }

    private fun TestScope.multiplayerSession() =
        MultiplayerGameSession(PlayerColor.WHITE, connection, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
}
