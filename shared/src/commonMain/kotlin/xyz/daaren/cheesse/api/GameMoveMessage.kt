package xyz.daaren.cheesse.api

import kotlinx.serialization.Serializable

/**
 * Clients may only send types other than [Move] after they have received a [ServerMessage.Snapshot].
 * Older servers close the connection on types they do not know.
 */
@Serializable
sealed class ClientMessage {
    @Serializable
    data class Move(
        val moveUci: String,
    ) : ClientMessage()

    /** Protocol version 2. Allowed on either player's turn. */
    @Serializable
    data object Resign : ClientMessage()

    /** Protocol version 2. Asks the opponent to let the sender play their last move again. */
    @Serializable
    data object RequestTakeback : ClientMessage()

    /** Protocol version 2. Answers the open request of the opponent. */
    @Serializable
    data class RespondTakeback(
        val accept: Boolean,
    ) : ClientMessage()
}

/** The class names are part of the protocol, so do not move or rename existing messages. */
@Serializable
sealed class ServerMessage {
    /**
     * [startFen] and [movesUci] carry the full game history so clients can detect repetition draws.
     * Both are optional so clients stay compatible with servers that only send [fen].
     * [clock] is only set in timed games.
     */
    @Serializable
    data class Move(
        val fen: String,
        val startFen: String? = null,
        val movesUci: List<String> = emptyList(),
        val clock: ClockState? = null,
    ) : ServerMessage()

    @Serializable
    data class Error(
        val message: String,
    ) : ServerMessage()

    @Serializable
    data object GameStart : ServerMessage()

    /**
     * Protocol version 2. The complete game, sent first to every connecting player.
     * [opponentConnected] is only set while the game is active, and [opponentForfeitInMs] while the opponent is about to lose.
     * [timeControl] and [clock] are only set in timed games.
     */
    @Serializable
    data class Snapshot(
        val startFen: String,
        val movesUci: List<String>,
        val outcome: GameOutcome? = null,
        val opponentConnected: Boolean? = null,
        val opponentForfeitInMs: Long? = null,
        val timeControl: TimeControl? = null,
        val clock: ClockState? = null,
    ) : ServerMessage()

    /**
     * Protocol version 2. The last connection of a player closed, or the player connected again.
     * A disconnected player loses after [forfeitInMs], unless the opponent is gone as well.
     */
    @Serializable
    data class PlayerPresence(
        val color: PlayerColor,
        val connected: Boolean,
        val forfeitInMs: Long? = null,
    ) : ServerMessage()

    /** Protocol version 2. Sent once when the game finishes, after the final [Move] if there was one. */
    @Serializable
    data class GameEnded(
        val outcome: GameOutcome,
    ) : ServerMessage()

    /** Protocol version 2. The player of [by] asks to take back their last move, and the opponent has to answer. */
    @Serializable
    data class TakebackRequested(
        val by: PlayerColor,
    ) : ServerMessage()

    /**
     * Protocol version 2. The open request was answered, or cancelled by a move, a disconnect or the end of the game.
     * If it was [accepted], a [Move] with the shortened history follows.
     */
    @Serializable
    data class TakebackResolved(
        val accepted: Boolean,
    ) : ServerMessage()

    /** Stands in for message types of newer servers. It is never sent. */
    @Serializable
    data object Unknown : ServerMessage()
}
