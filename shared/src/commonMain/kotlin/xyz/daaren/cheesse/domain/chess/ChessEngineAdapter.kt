package xyz.daaren.cheesse.domain.chess

import xyz.daaren.cheesse.api.PlayerColor

interface ChessEngineAdapter {
    fun activePlayerColor(fen: String): PlayerColor

    fun applyMove(
        history: ChessGameHistory,
        moveUci: String,
    ): ChessMoveResult

    /** The game without its last [halfMoves]. */
    fun takeBack(
        history: ChessGameHistory,
        halfMoves: Int,
    ): ChessPosition

    fun getBoardState(history: ChessGameHistory): ChessBoardState
}
