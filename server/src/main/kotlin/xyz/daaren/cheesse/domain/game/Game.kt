package xyz.daaren.cheesse.domain.game

import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import java.util.UUID

data class Game(
    val id: Long,
    val fen: String,
    val pgn: String,
    val history: ChessGameHistory,
    val joinToken: UUID,
    val whiteSeat: PlayerSeat?,
    val blackSeat: PlayerSeat?,
    val status: GameStatus,
    val outcome: GameOutcome?,
    /** Null if the time is unlimited. */
    val clock: GameClock? = null,
) {
    fun seat(color: PlayerColor): PlayerSeat? = if (color == PlayerColor.WHITE) whiteSeat else blackSeat

    fun finish(outcome: GameOutcome): Game = copy(status = GameStatus.FINISHED, outcome = outcome)
}

data class PlayerSeat(
    val playerId: Long,
    val playerToken: UUID,
)
