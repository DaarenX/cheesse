package xyz.daaren.cheesse

import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessSquare
import xyz.daaren.cheesse.domain.chess.DefaultChessEngineAdapter
import xyz.daaren.cheesse.ui.game.board.ClickDecision
import xyz.daaren.cheesse.ui.game.board.MoveDecision
import xyz.daaren.cheesse.ui.game.board.resolveClick
import kotlin.test.Test
import kotlin.test.assertEquals

class BoardClickTest {
    private val start = legalMoves(ChessGameHistory())

    @Test
    fun `clicking an own movable piece selects it`() {
        assertEquals(select("e2"), resolveClick(start, null, sq("e2")))
    }

    @Test
    fun `clicking another own movable piece switches the selection`() {
        assertEquals(select("g1"), resolveClick(start, sq("e2"), sq("g1")))
    }

    @Test
    fun `clicking the selected piece again clears the selection`() {
        assertEquals(ClickDecision.Select(null), resolveClick(start, sq("e2"), sq("e2")))
    }

    @Test
    fun `clicking a square the piece cannot reach clears the selection`() {
        assertEquals(ClickDecision.Select(null), resolveClick(start, sq("e2"), sq("e5")))
    }

    @Test
    fun `pieces that cannot move are not selected`() {
        listOf("a1", "e7", "e4").forEach { assertEquals(ClickDecision.Select(null), resolveClick(start, null, sq(it)), it) }
    }

    @Test
    fun `clicking a reachable square plays the move`() {
        assertEquals(play("e2e4"), resolveClick(start, sq("e2"), sq("e4")))
    }

    @Test
    fun `clicking an opponent piece captures it`() {
        val moves = legalMoves(ChessGameHistory(movesUci = listOf("e2e4", "d7d5")))

        assertEquals(play("e4d5"), resolveClick(moves, sq("e4"), sq("d5")))
    }

    @Test
    fun `clicking a promotion square asks for the piece`() {
        val moves = legalMoves(ChessGameHistory(startFen = "7k/P7/8/8/8/8/8/K7 w - - 0 1"))

        assertEquals(ClickDecision.Move(MoveDecision.Promote("a7a8")), resolveClick(moves, sq("a7"), sq("a8")))
    }

    @Test
    fun `clicking the king and its target square castles`() {
        val moves = legalMoves(ChessGameHistory(startFen = "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1"))

        assertEquals(play("e1g1"), resolveClick(moves, sq("e1"), sq("g1")))
        assertEquals(play("e1c1"), resolveClick(moves, sq("e1"), sq("c1")))
    }

    private fun sq(name: String) = ChessSquare.fromString(name)

    private fun select(name: String) = ClickDecision.Select(sq(name))

    private fun play(uci: String) = ClickDecision.Move(MoveDecision.Play(uci))

    private fun legalMoves(history: ChessGameHistory): List<ChessMove> = DefaultChessEngineAdapter().getBoardState(history).legalMoves
}
