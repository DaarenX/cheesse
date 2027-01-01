package xyz.daaren.cheesse.data

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage

/** A session in which the opponent has to agree before a move is taken back. */
interface TakebackNegotiation : GameSession {
    fun requestTakeback()

    /** Answers the request of the opponent. */
    fun answerTakeback(accept: Boolean)
}

enum class TakebackStatus {
    NONE,

    /** The player waits for the answer of the opponent. */
    REQUESTED,

    /** The opponent waits for the answer of the player. */
    OFFERED,

    /** The last request of the player was accepted. */
    ACCEPTED,

    /** The last request of the player was declined, or cancelled because the game went on. */
    DECLINED,

    /** The server did not pass on the last request of the player. */
    UNAVAILABLE,
}

internal fun TakebackStatus.after(
    message: ServerMessage,
    playerColor: PlayerColor,
): TakebackStatus {
    val isOwnRequest = this == TakebackStatus.REQUESTED
    return when (message) {
        is ServerMessage.TakebackRequested -> if (message.by == playerColor) TakebackStatus.REQUESTED else TakebackStatus.OFFERED
        is ServerMessage.TakebackResolved ->
            when {
                !isOwnRequest -> TakebackStatus.NONE
                message.accepted -> TakebackStatus.ACCEPTED
                else -> TakebackStatus.DECLINED
            }
        is ServerMessage.Error -> if (isOwnRequest) TakebackStatus.UNAVAILABLE else this
        // The server repeats an open request after the snapshot.
        is ServerMessage.Snapshot, is ServerMessage.GameEnded -> TakebackStatus.NONE
        else -> this
    }
}
