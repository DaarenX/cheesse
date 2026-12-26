package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import java.util.concurrent.ConcurrentHashMap

/**
 * The open takeback request of every game, at most one each. Requests end when a player disconnects, so they are only
 * kept in memory, like the connections. Callers hold the lock of the game.
 */
@Component
class TakebackRequests(
    private val connections: GameConnectionRegistry,
) {
    private val requesters = ConcurrentHashMap<Long, PlayerColor>()

    /** The player who asked, or null if no request is open. */
    fun requesterOf(gameId: Long): PlayerColor? = requesters[gameId]

    fun open(
        gameId: Long,
        requester: PlayerColor,
    ) {
        requesters[gameId] = requester
        connections.broadcast(gameId, ServerMessage.TakebackRequested(requester))
    }

    /** Does nothing if no request is open. */
    fun close(
        gameId: Long,
        accepted: Boolean,
    ) {
        requesters.remove(gameId) ?: return
        connections.broadcast(gameId, ServerMessage.TakebackResolved(accepted))
    }
}
