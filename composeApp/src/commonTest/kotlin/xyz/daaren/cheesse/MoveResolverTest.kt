package xyz.daaren.cheesse

import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessSquare
import xyz.daaren.cheesse.ui.game.board.MoveDecision
import xyz.daaren.cheesse.ui.game.board.resolveMove
import kotlin.test.Test
import kotlin.test.assertEquals

class MoveResolverTest {
    private fun sq(name: String) = ChessSquare.fromString(name)

    private fun move(uci: String) = ChessMove(sq(uci.take(2)), sq(uci.substring(2, 4)), uci)

    private val legalMoves =
        listOf(move("e2e4"), move("e2e3"), move("a7a8q"), move("a7a8r"), move("a7a8b"), move("a7a8n"))

    @Test
    fun `dropping on a legal target plays that move`() {
        assertEquals(MoveDecision.Play("e2e4"), resolveMove(legalMoves, sq("e2"), sq("e4")))
    }

    @Test
    fun `dropping on a promotion square asks for the piece`() {
        assertEquals(MoveDecision.Promote("a7a8"), resolveMove(legalMoves, sq("a7"), sq("a8")))
    }

    @Test
    fun `dropping on an illegal target is rejected`() {
        assertEquals(MoveDecision.Illegal, resolveMove(legalMoves, sq("e2"), sq("e5")))
    }

    @Test
    fun `dropping back on the start square is rejected`() {
        assertEquals(MoveDecision.Illegal, resolveMove(legalMoves, sq("e2"), sq("e2")))
    }
}
