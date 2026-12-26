package xyz.daaren.cheesse.domain.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter

/** Decides what a player can take back, without saving anything. Whether the opponent agrees is not known here. */
@Component
class TakebackRules(
    private val chessEngineAdapter: ChessEngineAdapter,
    private val timekeeper: GameTimekeeper,
    private val rules: GameRules,
) {
    /** Why the player of [color] cannot take back a move, or null if that is possible. */
    fun obstacle(
        game: Game,
        color: PlayerColor,
    ): PlayerActionResult? =
        rules.unplayable(game)?.result ?: PlayerActionResult.NothingToTakeBack.takeIf { halfMoves(game, color) == null }

    /** Removes the last move of [color], together with the answer if there is one. It is the turn of [color] afterwards. */
    fun takeBack(
        game: Game,
        color: PlayerColor,
    ): GameChange<PlayerActionResult> {
        rules.unplayable(game)?.let { return it }
        val halfMoves = halfMoves(game, color) ?: return GameChange(PlayerActionResult.NothingToTakeBack)
        val (history, fen, pgn) = chessEngineAdapter.takeBack(game.history, halfMoves)
        val updated = game.copy(fen = fen, pgn = pgn, history = history, clock = timekeeper.afterTakeback(game))
        return GameChange(PlayerActionResult.Success(updated), updated)
    }

    private fun halfMoves(
        game: Game,
        color: PlayerColor,
    ): Int? = game.history.halfMovesToTakeBack(isOwnTurn = chessEngineAdapter.activePlayerColor(game.fen) == color)
}
