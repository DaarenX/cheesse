package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import org.springframework.web.reactive.socket.CloseStatus
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.domain.game.GameService
import xyz.daaren.cheesse.domain.game.MoveExecutionResult

/** Reacts to everything that happens on the connections of a game and tells the players about it. */
@Component
class GameSessionCoordinator(
    private val gameService: GameService,
    private val gamePlayService: GamePlayService,
    private val connections: GameConnectionRegistry,
    private val presence: PlayerPresenceMonitor,
    private val announcer: GameEndAnnouncer,
    private val locks: GameLocks,
) {
    suspend fun connected(connection: GameConnection) =
        locks.withLock(connection.gameId) {
            val game = gameService.getGame(connection.gameId)
            presence.playerConnects(game, connection.participant.color)
            connections.add(connection)
            connection.sendCurrentState(game)
            if (connections.areBothPlayersConnected(game.id)) {
                connections.broadcast(game.id, ServerMessage.GameStart)
            }
        }

    suspend fun received(
        connection: GameConnection,
        message: ClientMessage,
    ) = locks.withLock(connection.gameId) {
        when (message) {
            is ClientMessage.Move -> connection.handleResult(gamePlayService.executeMove(connection.participant, message.moveUci))
        }
    }

    suspend fun disconnected(connection: GameConnection) =
        locks.withLock(connection.gameId) {
            connections.remove(connection)
            presence.playerDisconnected(gameService.getGame(connection.gameId), connection.participant.color)
        }

    private fun GameConnection.sendCurrentState(game: Game) {
        if (protocolVersion >= 2) {
            send(snapshotOf(game))
        } else if (game.history.movesUci.isNotEmpty()) {
            send(game.toMoveMessage())
        }
    }

    private fun GameConnection.snapshotOf(game: Game): ServerMessage.Snapshot {
        val opponent = participant.color.opposite()
        return ServerMessage.Snapshot(
            startFen = game.history.startFen,
            movesUci = game.history.movesUci,
            outcome = game.outcome,
            opponentConnected = connections.isConnected(game.id, opponent).takeIf { game.status == GameStatus.ACTIVE },
            opponentForfeitInMs = presence.timeUntilForfeit(game.id, opponent)?.inWholeMilliseconds,
        )
    }

    private fun GameConnection.handleResult(result: MoveExecutionResult) =
        when (result) {
            is MoveExecutionResult.Success -> announceMove(result.game)
            is MoveExecutionResult.GameOver -> reject("Game is over: ${result.outcome.reason}")
            MoveExecutionResult.WaitingForOpponent -> reject("Waiting for an opponent to join")
            MoveExecutionResult.NotYourTurn -> reject("It is not your turn")
            is MoveExecutionResult.IllegalMove -> reject("Illegal move: ${result.moveUci}")
            MoveExecutionResult.GameNotFound -> {
                reject("Game $gameId does not exist")
                close(CloseStatus.POLICY_VIOLATION)
            }
        }

    private fun GameConnection.reject(reason: String) = send(ServerMessage.Error(reason))

    private fun announceMove(game: Game) {
        connections.broadcast(game.id, game.toMoveMessage())
        game.outcome?.let { announcer.gameEnded(game.id, it) }
    }
}

private fun Game.toMoveMessage() = ServerMessage.Move(fen = fen, startFen = history.startFen, movesUci = history.movesUci)
