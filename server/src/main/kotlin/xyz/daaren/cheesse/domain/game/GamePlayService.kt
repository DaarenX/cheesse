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
    ): MoveExecutionResult =
        gameStore.update(player.gameId) { game -> game.evaluateMove(player.color, moveUci) }
            ?: MoveExecutionResult.GameNotFound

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

    private fun Game.evaluateMove(
        color: PlayerColor,
        moveUci: String,
    ): GameChange<MoveExecutionResult> =
        when {
            status == GameStatus.WAITING -> GameChange(MoveExecutionResult.WaitingForOpponent)
            outcome != null -> GameChange(MoveExecutionResult.GameOver(outcome))
            chessEngineAdapter.activePlayerColor(fen) != color -> GameChange(MoveExecutionResult.NotYourTurn)
            else -> play(moveUci)
        }

    private fun Game.play(moveUci: String): GameChange<MoveExecutionResult> =
        when (val moveResult = chessEngineAdapter.applyMove(history, moveUci)) {
            is ChessMoveResult.IllegalMove -> GameChange(MoveExecutionResult.IllegalMove(moveUci))
            is ChessMoveResult.GameOver -> finishLegacyGame(moveResult)
            is ChessMoveResult.Success -> {
                val moved = afterMove(moveResult)
                GameChange(MoveExecutionResult.Success(moved), moved)
            }
        }

    private fun Game.afterMove(move: ChessMoveResult.Success): Game {
        val moved = copy(fen = move.fen, pgn = move.pgn, history = move.history)
        val outcome = chessEngineAdapter.getBoardState(move.history).gameResult.toOutcome()
        return if (outcome == null) moved else moved.finish(outcome)
    }

    /** Games that ended before the status column existed were migrated as active. */
    private fun Game.finishLegacyGame(moveResult: ChessMoveResult.GameOver): GameChange<MoveExecutionResult> {
        val outcome = moveResult.gameResult.toOutcome() ?: error("Game $id is over without an outcome")
        return GameChange(MoveExecutionResult.GameOver(outcome), finish(outcome))
    }
}
