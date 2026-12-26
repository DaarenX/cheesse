package xyz.daaren.cheesse.domain.chess

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TakebackTest {
    private val adapter = DefaultChessEngineAdapter()

    @Test
    fun `taking back moves restores the earlier position`() {
        val expected = adapter.applyMove(ChessGameHistory(), "e2e4") as ChessMoveResult.Success

        val position = adapter.takeBack(history("e2e4", "e7e5", "g1f3"), halfMoves = 2)

        assertEquals(ChessPosition(history("e2e4"), expected.fen, "e4"), position)
    }

    @Test
    fun `all moves can be taken back`() {
        assertEquals(ChessPosition(ChessGameHistory(), ChessGameHistory().startFen, ""), adapter.takeBack(history("e2e4"), halfMoves = 1))
    }

    @Test
    fun `an answered move is taken back together with the answer`() {
        assertEquals(1, history("e2e4").halfMovesToTakeBack(isOwnTurn = false))
        assertEquals(2, history("e2e4", "e7e5").halfMovesToTakeBack(isOwnTurn = true))
    }

    @Test
    fun `players without a move have nothing to take back`() {
        assertNull(history().halfMovesToTakeBack(isOwnTurn = true))
        assertNull(history().halfMovesToTakeBack(isOwnTurn = false))
        assertNull(history("e2e4").halfMovesToTakeBack(isOwnTurn = true))
    }

    private fun history(vararg movesUci: String) = ChessGameHistory(movesUci = movesUci.toList())
}
