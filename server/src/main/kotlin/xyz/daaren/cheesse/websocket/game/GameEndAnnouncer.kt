package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.ServerMessage

/** Has to be used whenever a game ends, no matter why. Callers hold the lock of the game. */
@Component
class GameEndAnnouncer(
    private val connections: GameConnectionRegistry,
    private val timers: GameTimers,
) {
    fun gameEnded(
        gameId: Long,
        outcome: GameOutcome,
    ) {
        timers.cancelAll(gameId)
        connections.broadcast(gameId, ServerMessage.GameEnded(outcome))
    }
}
