package xyz.daaren.cheesse.ui.game

import xyz.daaren.cheesse.domain.chess.ChessGameHistory

/**
 * Which position of a game is on display: the latest one, unless the player browses past ones.
 * Browsing never changes the game itself, which is [live].
 */
data class HistoryView(
    val live: ChessGameHistory,
    private val browsing: Browsing? = null,
    /** Whether the shown position follows from the one shown before by a single move, so that this move can be animated. */
    val isStepForward: Boolean = true,
) {
    data class Browsing(
        val ply: Int,
        /** The game when the player started browsing. */
        val knownGame: ChessGameHistory,
    )

    /** The number of half-moves that lead to the shown position. */
    val ply: Int = browsing?.ply ?: live.movesUci.size
    val position: ChessGameHistory = live.upTo(ply)
    val isLive: Boolean = browsing == null
    val hasNewMoves: Boolean = browsing != null && browsing.knownGame != live

    /** Shows the position after [ply] half-moves. The latest one ends browsing. */
    fun show(ply: Int): HistoryView {
        val target = ply.coerceAtLeast(0)
        return moveTo(live, if (target < live.movesUci.size) Browsing(target, browsing?.knownGame ?: live) else null)
    }

    /** Continues with the current state of the game. Browsing ends if the shown position is no longer a past one of it. */
    fun follow(game: ChessGameHistory): HistoryView {
        val isStillPast = ply < game.movesUci.size && game.upTo(ply) == position
        return moveTo(game, browsing?.takeIf { isStillPast })
    }

    private fun moveTo(
        game: ChessGameHistory,
        nextBrowsing: Browsing?,
    ): HistoryView {
        val next = HistoryView(game, nextBrowsing)
        val isSamePosition = next.position == position
        return next.copy(isStepForward = if (isSamePosition) isStepForward else next.position.withoutLastMove() == position)
    }
}

private fun ChessGameHistory.upTo(ply: Int) = copy(movesUci = movesUci.take(ply))
