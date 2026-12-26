package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.config.GameProperties
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.GamePlayService
import kotlin.time.Duration
import kotlin.time.toKotlinDuration

/**
 * Tells players of a running game when their opponent disappears or returns. Whoever stays away longer than the grace
 * period loses, provided that the opponent is there to win. Callers hold the lock of the game.
 */
@Component
class PlayerPresenceMonitor(
    private val connections: GameConnectionRegistry,
    private val timers: GameTimers,
    private val gamePlayService: GamePlayService,
    private val announcer: GameEndAnnouncer,
    properties: GameProperties,
) {
    private val gracePeriod = properties.disconnectGrace.toKotlinDuration()

    /** Has to be called before the new connection of the player is registered. */
    fun playerConnects(
        game: Game,
        color: PlayerColor,
    ) {
        if (!game.isMissing(color)) return
        timers.cancel(forfeitTimer(game.id, color))
        connections.broadcast(game.id, ServerMessage.PlayerPresence(color, connected = true))
    }

    /** Has to be called after a connection of the player is removed. */
    fun playerDisconnected(
        game: Game,
        color: PlayerColor,
    ) {
        if (!game.isMissing(color)) return
        timers.start(forfeitTimer(game.id, color), gracePeriod) { forfeit(game.id, color) }
        connections.broadcast(game.id, ServerMessage.PlayerPresence(color, connected = false, gracePeriod.inWholeMilliseconds))
    }

    /** The time left for a disconnected player, or null if no forfeit is pending. */
    fun timeUntilForfeit(
        gameId: Long,
        color: PlayerColor,
    ): Duration? = timers.remaining(forfeitTimer(gameId, color))

    private fun Game.isMissing(color: PlayerColor) = status == GameStatus.ACTIVE && !connections.isConnected(id, color)

    private suspend fun forfeit(
        gameId: Long,
        color: PlayerColor,
    ) {
        if (!connections.isConnected(gameId, color.opposite())) return
        gamePlayService.abandon(gameId, color)?.let { announcer.gameEnded(gameId, it) }
    }

    private fun forfeitTimer(
        gameId: Long,
        color: PlayerColor,
    ) = GameTimer(gameId, if (color == PlayerColor.WHITE) GameTimer.Purpose.WHITE_FORFEIT else GameTimer.Purpose.BLACK_FORFEIT)
}
