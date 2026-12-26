package xyz.daaren.cheesse.domain.game

import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.TimeControl
import java.util.UUID

data class CreatedGame(
    val gameId: Long,
    val joinToken: UUID,
    val playerId: Long,
    val playerToken: UUID,
    val color: PlayerColor,
    val timeControl: TimeControl?,
)

data class JoinedGame(
    val gameId: Long,
    val playerId: Long,
    val playerToken: UUID,
    val color: PlayerColor,
    val timeControl: TimeControl?,
)

data class AuthenticatedParticipant(
    val gameId: Long,
    val playerId: Long,
    val color: PlayerColor,
)

/** What happened to the game when a player acted. */
sealed interface PlayerActionResult {
    /** The move was played or taken back. A played move may have ended the game. */
    data class Success(
        val game: Game,
    ) : PlayerActionResult

    /** The action ended the game without a move. */
    data class GameEnded(
        val outcome: GameOutcome,
    ) : PlayerActionResult

    /** The player has not made a move that could be taken back. */
    data object NothingToTakeBack : PlayerActionResult

    data object WaitingForOpponent : PlayerActionResult

    data object NotYourTurn : PlayerActionResult

    data class IllegalMove(
        val moveUci: String,
    ) : PlayerActionResult

    /** The game had already ended, so nothing changed. */
    data class GameOver(
        val outcome: GameOutcome,
    ) : PlayerActionResult

    data object GameNotFound : PlayerActionResult
}
