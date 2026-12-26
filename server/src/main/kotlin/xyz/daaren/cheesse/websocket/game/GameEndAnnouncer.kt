package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.ServerMessage

/** Has to be used whenever a game ends, no matter why. Callers hold the lock of the game. */
@Component
class GameEndAnnouncer(
    private val connections: GameConnectionRegistry,
    private val timers: GameTimers,
    private val takebacks: TakebackRequests,
) {
    fun gameEnded(
        gameId: Long,
        outcome: GameOutcome,
    ) {
        timers.cancelAll(gameId)
        takebacks.close(gameId, accepted = false)
        connections.broadcast(gameId, ServerMessage.GameEnded(outcome))
    }
}
