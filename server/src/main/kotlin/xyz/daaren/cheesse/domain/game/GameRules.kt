package xyz.daaren.cheesse.domain.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessMoveResult
import xyz.daaren.cheesse.domain.chess.outcomeOf

/** Decides what an action does to a game, without saving anything. */
@Component
class GameRules(
    private val chessEngineAdapter: ChessEngineAdapter,
    private val timekeeper: GameTimekeeper,
) {
    /** A move after the flag has fallen loses on time, no matter whether it is legal. */
    fun move(
        game: Game,
        color: PlayerColor,
        moveUci: String,
    ): GameChange<PlayerActionResult> {
        val isTurn = chessEngineAdapter.activePlayerColor(game.fen) == color
        return unplayable(game) ?: if (isTurn) play(game, moveUci) else GameChange(PlayerActionResult.NotYourTurn)
    }

    /** What any action leads to if the game is not running or its time is up, or null if the game can go on. */
    fun unplayable(game: Game): GameChange<PlayerActionResult>? =
        when {
            game.status != GameStatus.ACTIVE -> notRunning(game)
            timekeeper.timeoutOutcome(game) != null -> settle(game).asPlayerAction(game)
            else -> null
        }

    fun resign(
        game: Game,
        color: PlayerColor,
    ): GameChange<PlayerActionResult> = endEarly(game, GameOutcome(color.opposite(), GameEndReason.RESIGNATION)).asPlayerAction(game)

    /**
     * Ends the game for a reason that is not on the board. Does nothing if it is not running. A result that was already
     * reached comes first: on time, or on the board in games from before the status column existed.
     */
    fun endEarly(
        game: Game,
        outcome: GameOutcome,
    ): GameChange<GameOutcome?> {
        if (game.status != GameStatus.ACTIVE) return GameChange(null)
        val actual = reachedOutcome(game) ?: outcome
        return GameChange(actual, finish(game, actual))
    }

    /** Stores a result that was already reached, but that nobody noticed. Does nothing if there is none. */
    fun settle(game: Game): GameChange<GameOutcome?> = reachedOutcome(game)?.let { endEarly(game, it) } ?: GameChange(null)

    private fun GameChange<GameOutcome?>.asPlayerAction(game: Game): GameChange<PlayerActionResult> =
        if (result == null) notRunning(game) else GameChange(PlayerActionResult.GameEnded(result), updated)

    private fun notRunning(game: Game): GameChange<PlayerActionResult> =
        GameChange(game.outcome?.let { PlayerActionResult.GameOver(it) } ?: PlayerActionResult.WaitingForOpponent)

    private fun play(
        game: Game,
        moveUci: String,
    ): GameChange<PlayerActionResult> =
        when (val moveResult = chessEngineAdapter.applyMove(game.history, moveUci)) {
            is ChessMoveResult.IllegalMove -> GameChange(PlayerActionResult.IllegalMove(moveUci))
            // Games that ended before the status column existed were migrated as active.
            is ChessMoveResult.GameOver -> settle(game).let { GameChange(PlayerActionResult.GameOver(it.result!!), it.updated) }
            is ChessMoveResult.Success -> afterMove(game, moveResult).let { GameChange(PlayerActionResult.Success(it), it) }
        }

    private fun afterMove(
        game: Game,
        move: ChessMoveResult.Success,
    ): Game {
        val moved = game.copy(fen = move.fen, pgn = move.pgn, history = move.history, clock = timekeeper.afterMove(game))
        return chessEngineAdapter.outcomeOf(move.history)?.let { finish(moved, it) } ?: moved
    }

    private fun reachedOutcome(game: Game): GameOutcome? = chessEngineAdapter.outcomeOf(game.history) ?: timekeeper.timeoutOutcome(game)

    private fun finish(
        game: Game,
        outcome: GameOutcome,
    ): Game = game.finish(outcome).copy(clock = timekeeper.stop(game))
}
