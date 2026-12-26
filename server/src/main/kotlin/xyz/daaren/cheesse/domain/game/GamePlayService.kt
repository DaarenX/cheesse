package xyz.daaren.cheesse.domain.game

import org.springframework.stereotype.Service
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessMoveResult
import xyz.daaren.cheesse.domain.chess.toOutcome

/** Everything a player can do in a running game. */
@Service
class GamePlayService(
    private val gameStore: GameStore,
    private val chessEngineAdapter: ChessEngineAdapter,
) {
    suspend fun executeMove(
        player: AuthenticatedParticipant,
        moveUci: String,
    ): PlayerActionResult =
        gameStore.update(player.gameId) { game -> game.evaluateMove(player.color, moveUci) }
            ?: PlayerActionResult.GameNotFound

    /** Allowed on either player's turn. */
    suspend fun resign(player: AuthenticatedParticipant): PlayerActionResult =
        gameStore.update(player.gameId) { game -> game.evaluateResignation(player.color) }
            ?: PlayerActionResult.GameNotFound

    /** Ends the game because the player of [color] left it. Returns null if there is no running game to end. */
    suspend fun abandon(
        gameId: Long,
        color: PlayerColor,
    ): GameOutcome? = gameStore.update(gameId) { it.endEarly(GameOutcome(color.opposite(), GameEndReason.ABANDONMENT)) }

    /** A result on the board comes first. Only games from before the status column existed can have one and still be active. */
    private fun Game.endEarly(outcome: GameOutcome): GameChange<GameOutcome?> {
        if (status != GameStatus.ACTIVE) return GameChange(null)
        val actual = chessEngineAdapter.getBoardState(history).gameResult.toOutcome() ?: outcome
        return GameChange(actual, finish(actual))
    }

    private fun Game.evaluateResignation(color: PlayerColor): GameChange<PlayerActionResult> {
        val ending = endEarly(GameOutcome(color.opposite(), GameEndReason.RESIGNATION))
        return if (ending.result == null) {
            GameChange(notRunning() ?: error("Game $id could not be resigned"))
        } else {
            GameChange(PlayerActionResult.GameEnded(ending.result), ending.updated)
        }
    }

    /** Why nobody can act in this game, or null if it is running. */
    private fun Game.notRunning(): PlayerActionResult? =
        when {
            status == GameStatus.WAITING -> PlayerActionResult.WaitingForOpponent
            outcome != null -> PlayerActionResult.GameOver(outcome)
            else -> null
        }

    private fun Game.evaluateMove(
        color: PlayerColor,
        moveUci: String,
    ): GameChange<PlayerActionResult> {
        notRunning()?.let { return GameChange(it) }
        return when {
            chessEngineAdapter.activePlayerColor(fen) != color -> GameChange(PlayerActionResult.NotYourTurn)
            else -> play(moveUci)
        }
    }

    private fun Game.play(moveUci: String): GameChange<PlayerActionResult> =
        when (val moveResult = chessEngineAdapter.applyMove(history, moveUci)) {
            is ChessMoveResult.IllegalMove -> GameChange(PlayerActionResult.IllegalMove(moveUci))
            is ChessMoveResult.GameOver -> finishLegacyGame(moveResult)
            is ChessMoveResult.Success -> {
                val moved = afterMove(moveResult)
                GameChange(PlayerActionResult.Success(moved), moved)
            }
        }

    private fun Game.afterMove(move: ChessMoveResult.Success): Game {
        val moved = copy(fen = move.fen, pgn = move.pgn, history = move.history)
        val outcome = chessEngineAdapter.getBoardState(move.history).gameResult.toOutcome()
        return if (outcome == null) moved else moved.finish(outcome)
    }

    /** Games that ended before the status column existed were migrated as active. */
    private fun Game.finishLegacyGame(moveResult: ChessMoveResult.GameOver): GameChange<PlayerActionResult> {
        val outcome = moveResult.gameResult.toOutcome() ?: error("Game $id is over without an outcome")
        return GameChange(PlayerActionResult.GameOver(outcome), finish(outcome))
    }
}
