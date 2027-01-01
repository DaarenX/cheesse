package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.chess.ChessMoveList
import xyz.daaren.cheesse.ui.game.HistoryView
import xyz.daaren.cheesse.ui.game.history.ListedMove
import xyz.daaren.cheesse.ui.game.history.MoveRow
import xyz.daaren.cheesse.ui.game.history.rows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HistoryViewTest {
    private val live = HistoryView(history("e2e4", "e7e5", "g1f3"))

    @Test
    fun `the latest position is shown until the player browses`() {
        assertTrue(live.isLive)
        assertEquals(3, live.ply)

        val later = live.follow(history("e2e4", "e7e5", "g1f3", "b8c6"))

        assertEquals(4, later.ply)
        assertFalse(later.hasNewMoves)
    }

    @Test
    fun `browsing shows the position after a move`() {
        val browsing = live.show(1)

        assertFalse(browsing.isLive)
        assertEquals(history("e2e4"), browsing.position)
        assertEquals(live.live, browsing.live)
    }

    @Test
    fun `only existing positions can be shown`() {
        assertEquals(0, live.show(-1).ply)
        assertEquals(live, live.show(4))
    }

    @Test
    fun `new moves do not move the view but are announced`() {
        val browsing = live.show(1).follow(history("e2e4", "e7e5", "g1f3", "b8c6"))

        assertEquals(1, browsing.ply)
        assertTrue(browsing.hasNewMoves)
        assertFalse(browsing.show(4).hasNewMoves)
    }

    @Test
    fun `stepping through the new moves keeps the announcement until the latest one`() {
        val browsing = live.show(1).follow(history("e2e4", "e7e5", "g1f3", "b8c6"))

        assertTrue(browsing.show(2).hasNewMoves)
    }

    @Test
    fun `the view returns to the game when its position was taken back`() {
        val browsing = live.show(2)

        assertTrue(browsing.follow(history("e2e4")).isLive)
        assertTrue(browsing.follow(history("e2e4", "c7c5", "g1f3")).isLive)
    }

    @Test
    fun `only single steps forward are animated`() {
        assertTrue(live.follow(history("e2e4", "e7e5", "g1f3", "b8c6")).isStepForward)
        assertTrue(live.show(1).show(2).isStepForward)
        assertFalse(live.show(2).isStepForward)
        assertFalse(live.show(0).show(2).isStepForward)
        assertFalse(live.follow(history("e2e4", "e7e5")).isStepForward)
    }

    @Test
    fun `an update of the same position does not change the animation`() {
        assertTrue(
            live
                .show(1)
                .show(2)
                .follow(live.live)
                .isStepForward,
        )
        assertFalse(live.show(2).follow(live.live).isStepForward)
    }

    @Test
    fun `moves are listed in pairs`() {
        val rows = ChessMoveList(listOf("e4", "e5", "Nf3")).rows()

        assertEquals(listOf(MoveRow(1, ListedMove(1, "e4"), ListedMove(2, "e5")), MoveRow(2, ListedMove(3, "Nf3"), null)), rows)
    }

    @Test
    fun `the first pair has a gap when black starts`() {
        val rows = ChessMoveList(listOf("e5", "Nf3"), firstNumber = 12, firstColor = PlayerColor.BLACK).rows()

        assertEquals(listOf(MoveRow(12, null, ListedMove(1, "e5")), MoveRow(13, ListedMove(2, "Nf3"), null)), rows)
    }

    private fun history(vararg movesUci: String) = ChessGameHistory(movesUci = movesUci.toList())
}
