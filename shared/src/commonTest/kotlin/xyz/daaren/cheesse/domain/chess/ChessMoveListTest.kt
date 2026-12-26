package xyz.daaren.cheesse.domain.chess

import xyz.daaren.cheesse.api.PlayerColor
import kotlin.test.Test
import kotlin.test.assertEquals

class ChessMoveListTest {
    @Test
    fun `a new game has no moves and starts with number one`() {
        assertEquals(ChessMoveList(emptyList(), firstNumber = 1, firstColor = PlayerColor.WHITE), moveList())
    }

    @Test
    fun `captures and castling use standard notation`() {
        val moves = moveList("e2e4", "d7d5", "e4d5", "d8d5", "g1f3", "c8g4", "f1e2", "b8c6", "e1g1", "e8c8")

        assertEquals(listOf("e4", "d5", "exd5", "Qxd5", "Nf3", "Bg4", "Be2", "Nc6", "O-O", "O-O-O"), moves.san)
    }

    @Test
    fun `check and mate are marked`() {
        assertEquals(listOf("e4", "f6", "Qh5+"), moveList("e2e4", "f7f6", "d1h5").san)
        assertEquals(listOf("f3", "e5", "g4", "Qh4#"), moveList("f2f3", "e7e5", "g2g4", "d8h4").san)
    }

    @Test
    fun `promotions name the new piece`() {
        assertEquals(listOf("a8=N"), moveList("a7a8n", startFen = "8/P6k/8/8/8/8/8/K7 w - - 0 1").san)
    }

    @Test
    fun `numbering follows the start position`() {
        val moves = moveList("e7e5", startFen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 12")

        assertEquals(ChessMoveList(listOf("e5"), firstNumber = 12, firstColor = PlayerColor.BLACK), moves)
    }

    private fun moveList(
        vararg movesUci: String,
        startFen: String = ChessGameHistory().startFen,
    ) = DefaultChessEngineAdapter().getBoardState(ChessGameHistory(startFen, movesUci.toList())).moves
}
