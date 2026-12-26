package xyz.daaren.cheesse.persistence.game

import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.GameClock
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
        clock = toClock(),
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
    ).withClock(game.clock)

/** Null stands for unlimited time. */
fun GameEntity.withClock(clock: GameClock?): GameEntity =
    copy(
        timeInitialMs = clock?.control?.initialMs,
        timeIncrementMs = clock?.control?.incrementMs,
        whiteRemainingMs = clock?.whiteMs,
        blackRemainingMs = clock?.blackMs,
        turnStartedAt = clock?.turnStartedAt,
    )

private fun GameEntity.toClock(): GameClock? {
    val control = TimeControl(timeInitialMs ?: return null, timeIncrementMs ?: 0)
    return GameClock(
        control = control,
        whiteMs = whiteRemainingMs ?: control.initialMs,
        blackMs = blackRemainingMs ?: control.initialMs,
        turnStartedAt = turnStartedAt,
    )
}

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
