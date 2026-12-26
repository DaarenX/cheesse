package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.GameTimekeeper

/** Describes the state of a game to its players. */
@Component
class GameMessageFactory(
    private val connections: GameConnectionRegistry,
    private val presence: PlayerPresenceMonitor,
    private val timekeeper: GameTimekeeper,
) {
    fun move(game: Game) =
        ServerMessage.Move(
            fen = game.fen,
            startFen = game.history.startFen,
            movesUci = game.history.movesUci,
            clock = timekeeper.clockState(game),
        )

    /** The complete game as the player of [viewer] sees it. */
    fun snapshot(
        game: Game,
        viewer: PlayerColor,
    ) = ServerMessage.Snapshot(
        startFen = game.history.startFen,
        movesUci = game.history.movesUci,
        outcome = game.outcome,
        opponentConnected = connections.isConnected(game.id, viewer.opposite()).takeIf { game.status == GameStatus.ACTIVE },
        opponentForfeitInMs = presence.timeUntilForfeit(game.id, viewer.opposite())?.inWholeMilliseconds,
        timeControl = game.clock?.control,
        clock = timekeeper.clockState(game),
    )
}
