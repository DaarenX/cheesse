package xyz.daaren.cheesse.ui.game.board

import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessSquare

/** What moving a piece from one square to another means, no matter whether it is dragged or clicked. */
sealed interface MoveDecision {
    data class Play(
        val uci: String,
    ) : MoveDecision

    /** Several legal moves share the target, so the player still has to pick a promotion piece. */
    data class Promote(
        val baseUci: String,
    ) : MoveDecision

    data object Illegal : MoveDecision
}

fun resolveMove(
    legalMoves: List<ChessMove>,
    from: ChessSquare,
    to: ChessSquare,
): MoveDecision {
    val candidates = legalMoves.filter { it.from == from && it.to == to }
    return when {
        candidates.size > 1 -> MoveDecision.Promote(from.name + to.name)
        candidates.size == 1 -> MoveDecision.Play(candidates.single().uci)
        else -> MoveDecision.Illegal
    }
}
