package xyz.daaren.cheesse.ui.game.history

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessMoveList

/** A move in the list. The position after it is reached with [ply] half-moves. */
internal data class ListedMove(
    val ply: Int,
    val san: String,
)

/** One numbered pair. [white] is only missing if black made the first move of the game. */
internal data class MoveRow(
    val number: Int,
    val white: ListedMove?,
    val black: ListedMove?,
)

internal fun ChessMoveList.rows(): List<MoveRow> {
    val moves = san.mapIndexed { index, move -> ListedMove(index + 1, move) }
    val padded = if (firstColor == PlayerColor.BLACK) listOf(null) + moves else moves
    return padded.chunked(2).mapIndexed { index, pair -> MoveRow(firstNumber + index, pair[0], pair.getOrNull(1)) }
}

/** The index of the row that contains the move leading to [ply], or 0 for the start position. */
internal fun ChessMoveList.rowOf(ply: Int): Int {
    val gap = if (firstColor == PlayerColor.BLACK) 1 else 0
    return ((ply - 1 + gap) / 2).coerceAtLeast(0)
}
