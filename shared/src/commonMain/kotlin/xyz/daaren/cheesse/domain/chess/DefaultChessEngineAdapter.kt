package xyz.daaren.cheesse.domain.chess

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.chess.core.ChessGame

class DefaultChessEngineAdapter : ChessEngineAdapter {
    override fun activePlayerColor(fen: String): PlayerColor {
        val parts = fen.split(" ")
        return if (parts.getOrNull(1) == "b") PlayerColor.BLACK else PlayerColor.WHITE
    }

    override fun applyMove(
        history: ChessGameHistory,
        moveUci: String,
    ): ChessMoveResult {
        val chessGame = replay(history)
        val gameResult = chessGame.getGameResult().toDomain()
        return when {
            gameResult.isOver -> ChessMoveResult.GameOver(gameResult)
            !chessGame.makeUciMove(moveUci) -> ChessMoveResult.IllegalMove(moveUci)
            else -> ChessMoveResult.Success(history.withMove(moveUci), chessGame.getFen(), chessGame.getPgn())
        }
    }

    override fun takeBack(
        history: ChessGameHistory,
        halfMoves: Int,
    ): ChessPosition {
        val shortened = history.copy(movesUci = history.movesUci.dropLast(halfMoves))
        val chessGame = replay(shortened)
        return ChessPosition(shortened, chessGame.getFen(), chessGame.getPgn())
    }

    override fun getBoardState(history: ChessGameHistory): ChessBoardState {
        val chessGame = replay(history)
        val pieces =
            chessGame.getBoard().getAllPieces().map { (piece, square) ->
                piece.toDomain() to square.toDomain()
            }
        val gameResult = chessGame.getGameResult().toDomain()
        val legalMoves = if (gameResult.isOver) emptyList() else chessGame.getLegalMoves().map { it.toDomain() }

        return ChessBoardState(
            piecePositions = pieces,
            legalMoves = legalMoves,
            turn = chessGame.getCurrentPlayer().toPlayerColor(),
            capturedPieces = chessGame.getCapturedPieces().map { it.toDomain() },
            gameResult = gameResult,
            lastMove = chessGame.getMoveHistory().lastOrNull()?.toDomain(),
            checkedKingSquare = chessGame.getCheckedKingSquare()?.toDomain(),
            moves = moveList(chessGame, history.startFen),
        )
    }

    /** The last field of a FEN is the number of the next move. */
    private fun moveList(
        chessGame: ChessGame,
        startFen: String,
    ) = ChessMoveList(
        san = chessGame.getPgn().split(" ").filter { it.isNotEmpty() },
        firstNumber = startFen.substringAfterLast(" ").toIntOrNull() ?: 1,
        firstColor = activePlayerColor(startFen),
    )

    // Loading only the latest FEN would drop the position history that repetition detection needs.
    private fun replay(history: ChessGameHistory): ChessGame = ChessGame.fromHistory(history.startFen, history.movesUci)
}
