package xyz.daaren.cheesse.ui.game.board

import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessSquare

/** What clicking a square of the board means. */
sealed interface ClickDecision {
    /** Changes the selected piece. Null clears the selection. */
    data class Select(
        val square: ChessSquare?,
    ) : ClickDecision

    data class Move(
        val move: MoveDecision,
    ) : ClickDecision
}

fun resolveClick(
    legalMoves: List<ChessMove>,
    selected: ChessSquare?,
    clicked: ChessSquare,
): ClickDecision {
    val move = selected?.let { resolveMove(legalMoves, it, clicked) } ?: MoveDecision.Illegal
    val isOtherMovablePiece = clicked != selected && legalMoves.any { it.from == clicked }
    return when {
        move != MoveDecision.Illegal -> ClickDecision.Move(move)
        isOtherMovablePiece -> ClickDecision.Select(clicked)
        else -> ClickDecision.Select(null)
    }
}
