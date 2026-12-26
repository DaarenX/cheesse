package xyz.daaren.cheesse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.domain.chess.ChessSquare
import xyz.daaren.cheesse.ui.game.GameScreenModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryBrowsingTest {
    private val session = OfflineGameSession()
    private val model by lazy { GameScreenModel(session) }
    private val state get() = model.gameState.value

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `stepping back and forward shows the position after each move`() {
        play("e2e4", "d7d5", "e4d5")

        model.showPosition(2)
        assertEquals("d7d5", state.lastMove?.uci)
        assertTrue(state.capturedPieces.isEmpty())

        model.showPosition(3)
        assertEquals("e4d5", state.lastMove?.uci)
        assertEquals(1, state.capturedPieces.size)
        assertTrue(state.history.isLive)
    }

    @Test
    fun `the move list and the result stay those of the game`() {
        play("f2f3", "e7e5", "g2g4", "d8h4")

        model.showPosition(0)

        assertNull(state.lastMove)
        assertNull(state.checkedKingSquare)
        assertEquals(listOf("f3", "e5", "g4", "Qh4#"), state.history.moves.san)
        assertEquals(GameEndReason.CHECKMATE, state.outcome?.reason)
        model.showPosition(4)
        assertEquals(ChessSquare.fromString("e1"), state.checkedKingSquare)
    }

    @Test
    fun `no moves can be made while browsing`() {
        play("e2e4", "e7e5")
        model.showPosition(0)

        model.makeMove("d2d4")

        assertTrue(state.legalMoves.isEmpty())
        assertEquals(listOf("e2e4", "e7e5"), session.state.value.history.movesUci)
    }

    @Test
    fun `returning to the latest position allows moves again`() {
        play("e2e4", "e7e5")
        model.showPosition(1)
        model.showPosition(2)

        model.makeMove("g1f3")

        assertEquals(3, state.history.shownPly)
    }

    @Test
    fun `a move of the opponent does not interrupt browsing`() =
        runTest {
            play("e2e4", "e7e5")
            model.showPosition(1)

            session.sendMove("g1f3")

            val browsing = model.gameState.first { it.history.moves.san.size == 3 }
            assertEquals("e2e4", browsing.lastMove?.uci)
            assertTrue(browsing.history.hasNewMoves)
            assertFalse(browsing.history.isLive)
        }

    private fun play(vararg moves: String) = moves.forEach(model::makeMove)
}
