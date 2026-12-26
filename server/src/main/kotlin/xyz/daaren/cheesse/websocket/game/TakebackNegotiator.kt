package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.domain.game.PlayerActionResult

/** Passes takeback requests on to the opponent and carries them out once accepted. Callers hold the lock of the game. */
@Component
class TakebackNegotiator(
    private val gamePlayService: GamePlayService,
    private val connections: GameConnectionRegistry,
    private val requests: TakebackRequests,
) {
    /** Returns why the request is not possible, or null if the opponent was asked. */
    suspend fun request(connection: GameConnection): PlayerActionResult? {
        val obstacle = gamePlayService.takebackObstacle(connection.participant)
        val refusal = if (obstacle == null) refusal(connection) else null
        when {
            obstacle != null -> return obstacle
            refusal != null -> connection.send(ServerMessage.Error(refusal))
            else -> requests.open(connection.gameId, connection.participant.color)
        }
        return null
    }

    /** Returns what happened to the game, or null if it stays as it is. */
    suspend fun respond(
        connection: GameConnection,
        accept: Boolean,
    ): PlayerActionResult? {
        val requester = requests.requesterOf(connection.gameId)
        when {
            requester == null -> connection.send(ServerMessage.Error("There is no takeback request"))
            requester == connection.participant.color -> connection.send(ServerMessage.Error("You cannot answer your own takeback request"))
            !accept -> requests.close(connection.gameId, accepted = false)
            else -> {
                val result = gamePlayService.takeBack(connection.gameId, requester)
                requests.close(connection.gameId, accepted = result is PlayerActionResult.Success)
                return result
            }
        }
        return null
    }

    private fun refusal(connection: GameConnection): String? {
        val opponents = connections.of(connection.gameId).filter { it.participant.color != connection.participant.color }
        return when {
            requests.requesterOf(connection.gameId) != null -> "There is already a takeback request"
            opponents.isEmpty() -> "Your opponent is not connected"
            opponents.none { it.protocolVersion >= 2 } -> "The app of your opponent does not support takebacks"
            else -> null
        }
    }
}
