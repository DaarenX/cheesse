package xyz.daaren.cheesse.domain.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessPieceType
import java.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Reads and advances the clocks of games. All answers refer to the current time. Unlimited games have no clock. */
@Component
class GameTimekeeper(
    private val chessEngineAdapter: ChessEngineAdapter,
    private val clock: Clock,
) {
    fun clockState(game: Game): ClockState? = game.clock?.stateAt(turnOf(game), clock.instant())

    /** Returns null if no clock is running. */
    fun timeLeft(game: Game): Duration? {
        val state = clockState(game) ?: return null
        return when (state.running) {
            PlayerColor.WHITE -> state.whiteMs.milliseconds
            PlayerColor.BLACK -> state.blackMs.milliseconds
            null -> null
        }
    }

    /** Returns null if there is no clock to start, or if it has been started before. */
    fun start(game: Game): Game? {
        val gameClock = game.clock ?: return null
        if (game.status != GameStatus.ACTIVE || gameClock.turnStartedAt != null) return null
        return game.copy(clock = gameClock.start(clock.instant()))
    }

    fun stop(game: Game): GameClock? = game.clock?.stop(turnOf(game), clock.instant())

    /** The clock after the player to move in [game] has moved. */
    fun afterMove(game: Game): GameClock? = game.clock?.afterMove(turnOf(game), clock.instant())

    /** Used time stays used. The clock of the player who may move again starts now. */
    fun afterTakeback(game: Game): GameClock? = game.clock?.let { if (it.turnStartedAt == null) it else stop(game)?.start(clock.instant()) }

    /** How the game ends because of the time, or null if there is time left. Nobody can win with only a king. */
    fun timeoutOutcome(game: Game): GameOutcome? {
        val loser = turnOf(game)
        if (game.clock?.isExpired(loser, clock.instant()) != true) return null
        val winner = loser.opposite().takeUnless { hasOnlyKing(game, it) }
        return GameOutcome(winner, GameEndReason.TIMEOUT)
    }

    private fun hasOnlyKing(
        game: Game,
        color: PlayerColor,
    ): Boolean {
        val pieces = chessEngineAdapter.getBoardState(game.history).piecePositions.map { (piece, _) -> piece }
        return pieces.filter { it.color == color }.all { it.type == ChessPieceType.KING }
    }

    private fun turnOf(game: Game): PlayerColor = chessEngineAdapter.activePlayerColor(game.fen)
}
