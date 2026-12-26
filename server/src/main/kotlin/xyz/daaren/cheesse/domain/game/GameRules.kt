package xyz.daaren.cheesse.domain.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.chess.ChessMoveResult
import xyz.daaren.cheesse.domain.chess.toOutcome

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
    ): GameChange<PlayerActionResult> =
        when {
            game.status != GameStatus.ACTIVE -> notRunning(game)
            timekeeper.timeoutOutcome(game) != null -> timeOut(game).asPlayerAction(game)
            chessEngineAdapter.activePlayerColor(game.fen) != color -> GameChange(PlayerActionResult.NotYourTurn)
            else -> play(game, moveUci)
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
        val actual = boardOutcome(game.history) ?: timekeeper.timeoutOutcome(game) ?: outcome
        return GameChange(actual, finish(game, actual))
    }

    /** Does nothing if there is time left. */
    fun timeOut(game: Game): GameChange<GameOutcome?> = timekeeper.timeoutOutcome(game)?.let { endEarly(game, it) } ?: GameChange(null)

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
            is ChessMoveResult.GameOver -> finishLegacyGame(game, moveResult)
            is ChessMoveResult.Success -> afterMove(game, moveResult).let { GameChange(PlayerActionResult.Success(it), it) }
        }

    private fun afterMove(
        game: Game,
        move: ChessMoveResult.Success,
    ): Game {
        val moved = game.copy(fen = move.fen, pgn = move.pgn, history = move.history, clock = timekeeper.afterMove(game))
        return boardOutcome(move.history)?.let { finish(moved, it) } ?: moved
    }

    /** Games that ended before the status column existed were migrated as active. */
    private fun finishLegacyGame(
        game: Game,
        moveResult: ChessMoveResult.GameOver,
    ): GameChange<PlayerActionResult> {
        val outcome = moveResult.gameResult.toOutcome() ?: error("Game ${game.id} is over without an outcome")
        return GameChange(PlayerActionResult.GameOver(outcome), finish(game, outcome))
    }

    private fun boardOutcome(history: ChessGameHistory): GameOutcome? = chessEngineAdapter.getBoardState(history).gameResult.toOutcome()

    private fun finish(
        game: Game,
        outcome: GameOutcome,
    ): Game = game.finish(outcome).copy(clock = timekeeper.stop(game))
}
