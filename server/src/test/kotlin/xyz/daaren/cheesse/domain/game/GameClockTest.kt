package xyz.daaren.cheesse.domain.game

import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.PlayerColor.BLACK
import xyz.daaren.cheesse.api.PlayerColor.WHITE
import xyz.daaren.cheesse.api.TimeControl
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameClockTest {
    private val start = Instant.parse("2026-01-01T12:00:00Z")
    private val stopped = GameClock(TimeControl(initialMs = 180_000, incrementMs = 2_000))
    private val running = stopped.start(start)

    @Test
    fun `nothing runs before the clock is started`() {
        assertEquals(ClockState(180_000, 180_000, running = null), stopped.stateAt(WHITE, start.plusSeconds(60)))
        assertEquals(stopped, stopped.afterMove(WHITE, start.plusSeconds(60)))
        assertFalse(stopped.isExpired(WHITE, start.plusSeconds(3600)))
    }

    @Test
    fun `only the clock of the player to move runs`() {
        assertEquals(ClockState(170_000, 180_000, running = WHITE), running.stateAt(WHITE, start.plusSeconds(10)))
    }

    @Test
    fun `a move deducts the elapsed time, adds the increment and starts the other clock`() {
        val afterWhite = running.afterMove(WHITE, start.plusSeconds(10))
        val afterBlack = afterWhite.afterMove(BLACK, start.plusSeconds(15))

        assertEquals(ClockState(172_000, 180_000, running = BLACK), afterWhite.stateAt(BLACK, start.plusSeconds(10)))
        assertEquals(ClockState(172_000, 177_000, running = WHITE), afterBlack.stateAt(WHITE, start.plusSeconds(15)))
    }

    @Test
    fun `a clock expires exactly when no time is left`() {
        assertFalse(running.isExpired(WHITE, start.plusMillis(179_999)))
        assertTrue(running.isExpired(WHITE, start.plusMillis(180_000)))
        assertEquals(0, running.stateAt(WHITE, start.plusSeconds(500)).whiteMs)
    }

    @Test
    fun `stopping keeps the remaining time`() {
        val stopped = running.stop(WHITE, start.plusSeconds(10))

        assertEquals(ClockState(170_000, 180_000, running = null), stopped.stateAt(WHITE, start.plusSeconds(100)))
    }

    @Test
    fun `a system clock that jumps back does not add time`() {
        assertEquals(180_000, running.stateAt(WHITE, start.minusSeconds(5)).whiteMs)
    }

    @Test
    fun `time controls outside the limits are rejected`() {
        val valid = listOf(TimeControl(60_000, 0), TimeControl(10_800_000, 60_000))
        val invalid = listOf(TimeControl(59_999, 0), TimeControl(10_800_001, 0), TimeControl(60_000, -1), TimeControl(60_000, 60_001))

        valid.forEach { it.requireValid() }
        invalid.forEach { assertFailsWith<IllegalArgumentException>("$it") { it.requireValid() } }
    }
}
