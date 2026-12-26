package xyz.daaren.cheesse.domain.chess

import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome

/** The outcome of a game that ended on the board, or null while it is ongoing. */
fun ChessGameResult.toOutcome(): GameOutcome? =
    when (this) {
        ChessGameResult.Ongoing -> null
        is ChessGameResult.Win -> GameOutcome(winner, GameEndReason.CHECKMATE)
        ChessGameResult.Draw.Stalemate -> GameOutcome(null, GameEndReason.STALEMATE)
        ChessGameResult.Draw.ThreefoldRepetition -> GameOutcome(null, GameEndReason.THREEFOLD_REPETITION)
        ChessGameResult.Draw.FiftyMoveRule -> GameOutcome(null, GameEndReason.FIFTY_MOVE_RULE)
        ChessGameResult.Draw.InsufficientMaterial -> GameOutcome(null, GameEndReason.INSUFFICIENT_MATERIAL)
    }

/** How the game ended on the board, or null if it can continue. */
fun ChessEngineAdapter.outcomeOf(history: ChessGameHistory): GameOutcome? = getBoardState(history).gameResult.toOutcome()
