package xyz.daaren.cheesse

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.GameSessionState
import xyz.daaren.cheesse.data.OpponentPresence
import xyz.daaren.cheesse.domain.chess.ChessSquare
import xyz.daaren.cheesse.domain.chess.DefaultChessEngineAdapter
import xyz.daaren.cheesse.ui.game.GameScreenModel
import xyz.daaren.cheesse.ui.game.playerBarState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class GameScreenModelTest {
    private class FakeGameSession(
        override val playerColor: PlayerColor = PlayerColor.WHITE,
        private val turnAllowed: (PlayerColor) -> Boolean = { true },
    ) : GameSession {
        override val state = MutableStateFlow(GameSessionState())
        val sentMoves = mutableListOf<String>()
        var isClosed = false
            private set

        override fun isTurnAllowed(color: PlayerColor): Boolean = turnAllowed(color)

        override fun sendMove(moveUci: String) {
            sentMoves.add(moveUci)
            state.update { it.copy(history = it.history.withMove(moveUci)) }
        }

        override fun close() {
            isClosed = true
        }
    }

    @Test
    fun `initial game state reflects starting board and legal moves`() {
        val fakeSession = FakeGameSession(playerColor = PlayerColor.WHITE)
        val screenModel = GameScreenModel(fakeSession, DefaultChessEngineAdapter())

        val state = screenModel.gameState.value
        assertEquals(32, state.piecePositions.size)
        assertEquals(PlayerColor.WHITE, state.turn)
        assertEquals(20, state.legalMoves.size)
        assertTrue(state.capturedPieces.isEmpty())
        assertNull(state.outcome)
    }

    @Test
    fun `disallows legal moves when not player turn`() {
        val fakeSession = FakeGameSession(playerColor = PlayerColor.BLACK, turnAllowed = { false })
        val screenModel = GameScreenModel(fakeSession, DefaultChessEngineAdapter())

        val state = screenModel.gameState.value
        assertTrue(state.legalMoves.isEmpty())
        assertEquals(PlayerColor.WHITE, state.turn)
    }

    @Test
    fun `makeMove updates state optimistically`() {
        val fakeSession = FakeGameSession(playerColor = PlayerColor.WHITE)
        val screenModel = GameScreenModel(fakeSession, DefaultChessEngineAdapter())

        screenModel.makeMove("e2e4")

        val state = screenModel.gameState.value
        assertEquals(PlayerColor.BLACK, state.turn)
    }

    @Test
    fun `repeating a position three times ends the game in a draw`() {
        val screenModel = GameScreenModel(FakeGameSession(), DefaultChessEngineAdapter())

        repeat(2) { listOf("g1f3", "g8f6", "f3g1", "f6g8").forEach(screenModel::makeMove) }

        val state = screenModel.gameState.value
        assertEquals(GameOutcome(null, GameEndReason.THREEFOLD_REPETITION), state.outcome)
        assertTrue(state.legalMoves.isEmpty())
    }

    @Test
    fun `illegal moves are not sent`() {
        val session = FakeGameSession()

        GameScreenModel(session, DefaultChessEngineAdapter()).makeMove("e2e5")

        assertTrue(session.sentMoves.isEmpty())
    }

    @Test
    fun `a server outcome ends the game even when the board is not final`() {
        val outcome = GameOutcome(PlayerColor.WHITE, GameEndReason.RESIGNATION)
        val session = FakeGameSession().apply { state.value = GameSessionState(outcome = outcome) }

        val state = GameScreenModel(session, DefaultChessEngineAdapter()).gameState.value

        assertEquals(outcome, state.outcome)
        assertTrue(state.legalMoves.isEmpty())
    }

    @Test
    fun `the board accepts no moves while disconnected`() {
        val session = FakeGameSession().apply { state.value = GameSessionState(connection = ConnectionState.Reconnecting) }
        val screenModel = GameScreenModel(session, DefaultChessEngineAdapter())

        screenModel.makeMove("e2e4")

        assertTrue(
            screenModel.gameState.value.legalMoves
                .isEmpty(),
        )
        assertTrue(session.sentMoves.isEmpty())
    }

    @Test
    fun `the presence of the opponent is part of the game state`() {
        val session = FakeGameSession()
        val gone = OpponentPresence(isConnected = false, forfeitAt = TimeSource.Monotonic.markNow() + 60.seconds)
        session.state.value = GameSessionState(opponent = gone)

        val state = GameScreenModel(session, DefaultChessEngineAdapter()).gameState.value

        assertEquals(gone, state.opponent)
        assertEquals(gone, playerBarState(PlayerColor.BLACK, state, youColor = PlayerColor.WHITE).absence)
        assertNull(playerBarState(PlayerColor.WHITE, state, youColor = PlayerColor.WHITE).absence)
    }

    @Test
    fun `leaving the game closes the session`() {
        val session = FakeGameSession()
        val screenModel = GameScreenModel(session, DefaultChessEngineAdapter())
        assertFalse(session.isClosed)

        screenModel.onDispose()

        assertTrue(session.isClosed)
    }

    @Test
    fun `game state exposes last move and checked king`() {
        val screenModel = GameScreenModel(FakeGameSession(), DefaultChessEngineAdapter())

        listOf("e2e4", "f7f6", "d1h5").forEach(screenModel::makeMove)

        val state = screenModel.gameState.value
        assertEquals("d1h5", state.lastMove?.uci)
        assertEquals(ChessSquare.fromString("e8"), state.checkedKingSquare)
    }
}
