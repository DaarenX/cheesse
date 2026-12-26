package xyz.daaren.cheesse.domain.game

import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.TimeControl
import java.time.Duration
import java.time.Instant

/**
 * The clocks of a timed game. Only the current turn is measured, from [turnStartedAt] on. The clocks stand still while
 * that is null: before both players were connected, and after the end. Whose turn it is follows from the position.
 */
data class GameClock(
    val control: TimeControl,
    val whiteMs: Long = control.initialMs,
    val blackMs: Long = control.initialMs,
    val turnStartedAt: Instant? = null,
) {
    fun remainingMs(color: PlayerColor): Long = if (color == PlayerColor.WHITE) whiteMs else blackMs

    fun start(now: Instant): GameClock = copy(turnStartedAt = now)

    /** Deducts the time that [turn] has used so far. */
    fun stop(
        turn: PlayerColor,
        now: Instant,
    ): GameClock {
        val startedAt = turnStartedAt ?: return this
        val used = Duration.between(startedAt, now).toMillis().coerceAtLeast(0)
        return withRemaining(turn, (remainingMs(turn) - used).coerceAtLeast(0)).copy(turnStartedAt = null)
    }

    fun afterMove(
        mover: PlayerColor,
        now: Instant,
    ): GameClock {
        if (turnStartedAt == null) return this
        val stopped = stop(mover, now)
        return stopped.withRemaining(mover, stopped.remainingMs(mover) + control.incrementMs).start(now)
    }

    fun isExpired(
        turn: PlayerColor,
        now: Instant,
    ): Boolean = turnStartedAt != null && stop(turn, now).remainingMs(turn) == 0L

    fun stateAt(
        turn: PlayerColor,
        now: Instant,
    ): ClockState {
        val current = stop(turn, now)
        return ClockState(current.whiteMs, current.blackMs, running = turn.takeIf { turnStartedAt != null })
    }

    private fun withRemaining(
        color: PlayerColor,
        ms: Long,
    ) = if (color == PlayerColor.WHITE) copy(whiteMs = ms) else copy(blackMs = ms)
}

private val INITIAL_MS = Duration.ofMinutes(1).toMillis()..Duration.ofMinutes(180).toMillis()
private val INCREMENT_MS = 0..Duration.ofSeconds(60).toMillis()

fun TimeControl.requireValid(): TimeControl {
    require(initialMs in INITIAL_MS) { "The initial time has to be between 1 and 180 minutes" }
    require(incrementMs in INCREMENT_MS) { "The increment has to be between 0 and 60 seconds" }
    return this
}
