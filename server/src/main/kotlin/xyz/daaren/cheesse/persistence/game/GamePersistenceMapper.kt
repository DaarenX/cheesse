package xyz.daaren.cheesse.persistence.game

import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.PlayerSeat
import java.util.UUID

fun GameEntity.toDomainModel(): Game {
    val gameId = id ?: error("Game entity is missing id")

    return Game(
        id = gameId,
        fen = fen,
        pgn = pgn,
        history = ChessGameHistory(startFen, moveHistory.split(' ').filter { it.isNotEmpty() }),
        joinToken = joinToken,
        whiteSeat = toPlayerSeat("Game $gameId white", whitePlayerId, whitePlayerToken),
        blackSeat = toPlayerSeat("Game $gameId black", blackPlayerId, blackPlayerToken),
        status = status,
        outcome = endReason?.let { GameOutcome(winner, it) },
    )
}

/** Copies everything that changes while a game is played. Seats are only assigned by the repository's own queries. */
fun GameEntity.withStateOf(game: Game): GameEntity =
    copy(
        fen = game.fen,
        pgn = game.pgn,
        startFen = game.history.startFen,
        moveHistory = game.history.movesUci.joinToString(" "),
        status = game.status,
        winner = game.outcome?.winner,
        endReason = game.outcome?.reason,
    )

private fun toPlayerSeat(
    label: String,
    playerId: Long?,
    playerToken: UUID?,
): PlayerSeat? {
    if (playerId == null && playerToken == null) {
        return null
    }
    require(playerId != null && playerToken != null) { "$label player data is incomplete" }

    return PlayerSeat(playerId = playerId, playerToken = playerToken)
}
