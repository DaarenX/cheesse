package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import java.util.concurrent.ConcurrentHashMap

/** The live connections of every game. They exist in memory only, so all players of a game must use the same instance. */
@Component
class GameConnectionRegistry {
    private val connectionsByGameId = ConcurrentHashMap<Long, Set<GameConnection>>()

    fun add(connection: GameConnection) {
        connectionsByGameId.merge(connection.gameId, setOf(connection)) { existing, added -> existing + added }
    }

    fun remove(connection: GameConnection) {
        connectionsByGameId.computeIfPresent(connection.gameId) { _, connections -> (connections - connection).ifEmpty { null } }
    }

    fun isConnected(
        gameId: Long,
        color: PlayerColor,
    ): Boolean = connections(gameId).any { it.participant.color == color }

    fun areBothPlayersConnected(gameId: Long): Boolean = PlayerColor.entries.all { isConnected(gameId, it) }

    fun broadcast(
        gameId: Long,
        message: ServerMessage,
    ) = connections(gameId).forEach { it.send(message) }

    private fun connections(gameId: Long): Set<GameConnection> = connectionsByGameId[gameId].orEmpty()
}
