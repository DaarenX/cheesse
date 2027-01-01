package xyz.daaren.cheesse.domain.game

import org.springframework.stereotype.Service
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor

/** Everything that can happen in a running game. [GameRules] and [TakebackRules] decide, [GameStore] saves. */
@Service
class GamePlayService(
    private val gameStore: GameStore,
    private val rules: GameRules,
    private val takebackRules: TakebackRules,
    private val timekeeper: GameTimekeeper,
) {
    suspend fun executeMove(
        player: AuthenticatedParticipant,
        moveUci: String,
    ): PlayerActionResult =
        gameStore.update(player.gameId) { rules.move(it, player.color, moveUci) }
            ?: PlayerActionResult.GameNotFound

    /** Allowed on either player's turn. */
    suspend fun resign(player: AuthenticatedParticipant): PlayerActionResult =
        gameStore.update(player.gameId) { rules.resign(it, player.color) }
            ?: PlayerActionResult.GameNotFound

    /** Why the player cannot take back a move, or null if that is possible. Changes nothing. */
    suspend fun takebackObstacle(player: AuthenticatedParticipant): PlayerActionResult? {
        val game = gameStore.find(player.gameId) ?: return PlayerActionResult.GameNotFound
        return takebackRules.obstacle(game, player.color)
    }

    /** Takes back the last move of the player of [color]. The opponent has to agree before this is called. */
    suspend fun takeBack(
        gameId: Long,
        color: PlayerColor,
    ): PlayerActionResult = gameStore.update(gameId) { takebackRules.takeBack(it, color) } ?: PlayerActionResult.GameNotFound

    /** Ends the game because the player of [color] left it. Returns null if there is no running game to end. */
    suspend fun abandon(
        gameId: Long,
        color: PlayerColor,
    ): GameOutcome? = gameStore.update(gameId) { rules.endEarly(it, GameOutcome(color.opposite(), GameEndReason.ABANDONMENT)) }

    /** Finishes a game that is over on the board or on time, but still active. Returns null if it is not over. */
    suspend fun settle(gameId: Long): GameOutcome? = gameStore.update(gameId) { rules.settle(it) }

    /** Returns null if there is no clock to start, or if it has been started before. */
    suspend fun startClock(gameId: Long): Game? = gameStore.update(gameId) { game -> timekeeper.start(game).let { GameChange(it, it) } }
}
