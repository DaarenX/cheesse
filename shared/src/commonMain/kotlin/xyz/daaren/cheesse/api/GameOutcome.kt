package xyz.daaren.cheesse.api

import kotlinx.serialization.Serializable

@Serializable
enum class GameStatus {
    /** Created, but the second seat is still free. */
    WAITING,
    ACTIVE,
    FINISHED,
}

@Serializable
enum class GameEndReason {
    CHECKMATE,
    STALEMATE,
    THREEFOLD_REPETITION,
    FIFTY_MOVE_RULE,
    INSUFFICIENT_MATERIAL,
    RESIGNATION,
    TIMEOUT,
    ABANDONMENT,
}

/** How a game ended. No [winner] means a draw. */
@Serializable
data class GameOutcome(
    val winner: PlayerColor?,
    val reason: GameEndReason,
)
