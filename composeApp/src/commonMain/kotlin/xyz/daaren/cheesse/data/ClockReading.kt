package xyz.daaren.cheesse.data

import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark

/** Both clocks as the server last reported them, at [measuredAt]. Between two reports the client counts down itself. */
data class ClockReading(
    private val state: ClockState,
    private val measuredAt: TimeMark,
) {
    fun isRunning(color: PlayerColor): Boolean = state.running == color

    fun remaining(color: PlayerColor): Duration {
        val reported = (if (color == PlayerColor.WHITE) state.whiteMs else state.blackMs).milliseconds
        return if (isRunning(color)) (reported - measuredAt.elapsedNow()).coerceAtLeast(Duration.ZERO) else reported
    }

    /** The final times. A game only ends by timeout when the running clock is at zero, even if the client is slightly behind. */
    fun stopped(outcome: GameOutcome): ClockReading {
        fun finalMs(color: PlayerColor): Long =
            if (outcome.reason == GameEndReason.TIMEOUT && isRunning(color)) 0 else remaining(color).inWholeMilliseconds
        return copy(state = ClockState(finalMs(PlayerColor.WHITE), finalMs(PlayerColor.BLACK), running = null))
    }
}
