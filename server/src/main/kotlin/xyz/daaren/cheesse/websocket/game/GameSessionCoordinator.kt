package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import org.springframework.web.reactive.socket.CloseStatus
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.domain.game.GameService
import xyz.daaren.cheesse.domain.game.PlayerActionResult

/** Reacts to everything that happens on the connections of a game and tells the players about it. */
@Component
class GameSessionCoordinator(
    private val gameService: GameService,
    private val gamePlayService: GamePlayService,
    private val connections: GameConnectionRegistry,
    private val presence: PlayerPresenceMonitor,
    private val clocks: GameClockMonitor,
    private val announcer: GameEndAnnouncer,
    private val takebacks: TakebackRequests,
    private val negotiator: TakebackNegotiator,
    private val messages: GameMessageFactory,
    private val locks: GameLocks,
) {
    suspend fun connected(connection: GameConnection) =
        locks.withLock(connection.gameId) {
            val game = clocks.check(gameService.getGame(connection.gameId))
            presence.playerConnects(game, connection.participant.color)
            connections.add(connection)
            val isComplete = connections.areBothPlayersConnected(game.id)
            val started = if (isComplete) clocks.start(game) else null
            // A clock that has just started is news for everyone, otherwise only the new connection needs the state.
            val receivers = if (started == null) setOf(connection) else connections.of(game.id)
            receivers.forEach { it.sendCurrentState(started ?: game) }
            takebacks.requesterOf(game.id)?.let { connection.send(ServerMessage.TakebackRequested(it)) }
            if (isComplete) connections.broadcast(game.id, ServerMessage.GameStart)
        }

    suspend fun received(
        connection: GameConnection,
        message: ClientMessage,
    ) = locks.withLock(connection.gameId) {
        val result =
            when (message) {
                is ClientMessage.Move -> gamePlayService.executeMove(connection.participant, message.moveUci)
                ClientMessage.Resign -> gamePlayService.resign(connection.participant)
                ClientMessage.RequestTakeback -> negotiator.request(connection)
                is ClientMessage.RespondTakeback -> negotiator.respond(connection, message.accept)
            }
        result?.let { connection.handleResult(it) }
    }

    suspend fun disconnected(connection: GameConnection) =
        locks.withLock(connection.gameId) {
            connections.remove(connection)
            val isGone = !connections.isConnected(connection.gameId, connection.participant.color)
            if (isGone) takebacks.close(connection.gameId, accepted = false)
            presence.playerDisconnected(gameService.getGame(connection.gameId), connection.participant.color)
        }

    private fun GameConnection.sendCurrentState(game: Game) {
        if (protocolVersion >= 2) {
            send(messages.snapshot(game, participant.color))
        } else if (game.history.movesUci.isNotEmpty()) {
            send(messages.move(game))
        }
    }

    private fun GameConnection.handleResult(result: PlayerActionResult) =
        when (result) {
            is PlayerActionResult.Success -> announcePosition(result.game)
            is PlayerActionResult.GameEnded -> announcer.gameEnded(gameId, result.outcome)
            is PlayerActionResult.GameOver -> reject("Game is over: ${result.outcome.reason}")
            PlayerActionResult.WaitingForOpponent -> reject("Waiting for an opponent to join")
            PlayerActionResult.NotYourTurn -> reject("It is not your turn")
            PlayerActionResult.NothingToTakeBack -> reject("You have no move to take back")
            is PlayerActionResult.IllegalMove -> reject("Illegal move: ${result.moveUci}")
            PlayerActionResult.GameNotFound -> {
                reject("Game $gameId does not exist")
                close(CloseStatus.POLICY_VIOLATION)
            }
        }

    private fun GameConnection.reject(reason: String) = send(ServerMessage.Error(reason))

    /** After a move or a takeback. An open takeback request referred to the previous position. */
    private fun announcePosition(game: Game) {
        takebacks.close(game.id, accepted = false)
        clocks.watch(game)
        connections.broadcast(game.id, messages.move(game))
        game.outcome?.let { announcer.gameEnded(game.id, it) }
    }
}
