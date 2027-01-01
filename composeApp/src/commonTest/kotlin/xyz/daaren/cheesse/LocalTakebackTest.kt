package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.chess.ChessPieceType
import xyz.daaren.cheesse.ui.game.GameScreenModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalTakebackTest {
    @Test
    fun `undo removes one half-move at a time`() {
        val model = game("e2e4", "e7e5")

        model.undo()
        assertEquals(listOf("e4"), model.san())
        assertEquals(PlayerColor.BLACK, model.gameState.value.turn)
        assertEquals(
            "e2e4",
            model.gameState.value.lastMove
                ?.uci,
        )

        model.undo()
        assertTrue(model.san().isEmpty())
        assertNull(model.gameState.value.lastMove)
        assertFalse(model.gameState.value.canUndo)
    }

    @Test
    fun `undo at the start position changes nothing`() {
        val model = game()

        model.undo()

        assertFalse(model.gameState.value.canUndo)
        assertEquals(20, model.gameState.value.legalMoves.size)
    }

    @Test
    fun `undo returns a captured piece`() {
        val model = game("e2e4", "d7d5", "e4d5")
        assertEquals(1, model.gameState.value.capturedPieces.size)

        model.undo()

        assertTrue(
            model.gameState.value.capturedPieces
                .isEmpty(),
        )
        assertEquals(32, model.gameState.value.piecePositions.size)
    }

    @Test
    fun `castling can be played again after an undo`() {
        val model = game("e1g1", startFen = "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1")

        model.undo()

        assertTrue(
            model.gameState.value.legalMoves
                .any { it.uci == "e1g1" },
        )
    }

    @Test
    fun `undo turns a promoted piece back into a pawn`() {
        val model = game("a7a8q", startFen = "8/P6k/8/8/8/8/8/K7 w - - 0 1")

        model.undo()

        assertEquals(
            setOf(ChessPieceType.PAWN, ChessPieceType.KING),
            model.gameState.value.piecePositions
                .map { (piece, _) -> piece.type }
                .toSet(),
        )
    }

    @Test
    fun `a finished game continues after an undo`() {
        val model = game("f2f3", "e7e5", "g2g4", "d8h4")
        assertEquals(
            PlayerColor.BLACK,
            model.gameState.value.outcome
                ?.winner,
        )

        model.undo()

        assertNull(model.gameState.value.outcome)
        assertNull(model.gameState.value.checkedKingSquare)
        assertTrue(
            model.gameState.value.legalMoves
                .any { it.uci == "d8h4" },
        )
    }

    @Test
    fun `undone moves do not count for repetition`() {
        val knights = arrayOf("g1f3", "g8f6", "f3g1", "f6g8")
        val model = game(*knights, "g1f3", "g8f6", "f3g1")

        repeat(3) {
            model.undo()
            model.makeMove("f3g1")
        }

        assertNull(model.gameState.value.outcome)
        model.makeMove("f6g8")
        assertNull(
            model.gameState.value.outcome
                ?.winner,
        )
        assertTrue(model.gameState.value.outcome != null)
    }

    @Test
    fun `undo while browsing only returns to the game`() {
        val model = game("e2e4", "e7e5")
        model.showPosition(0)

        model.undo()

        assertTrue(model.gameState.value.history.isLive)
        assertEquals(listOf("e4", "e5"), model.san())
    }

    @Test
    fun `online games have no undo`() {
        val session = MultiplayerGameSession(PlayerColor.WHITE, FakeGameSessionConnection())

        assertFalse(GameScreenModel(session).gameState.value.canUndo)
        session.close()
    }

    private fun game(
        vararg moves: String,
        startFen: String = DEFAULT_FEN,
    ) = GameScreenModel(OfflineGameSession(initialHistory = ChessGameHistory(startFen))).apply { moves.forEach(::makeMove) }

    private fun GameScreenModel.san() = gameState.value.history.moves.san
}
