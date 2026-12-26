package xyz.daaren.cheesse

import xyz.daaren.cheesse.ui.game.formatClock
import xyz.daaren.cheesse.ui.game.formatCountdown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CountdownTest {
    @Test
    fun `a countdown shows started seconds and never goes below zero`() {
        assertEquals("1:00", formatCountdown(1.minutes))
        assertEquals("0:42", formatCountdown(41.seconds + 1.milliseconds))
        assertEquals("0:01", formatCountdown(1.milliseconds))
        assertEquals("0:00", formatCountdown(Duration.ZERO))
        assertEquals("0:00", formatCountdown((-3).seconds))
    }

    @Test
    fun `a clock shows hours and minutes`() {
        assertEquals("3:00", formatClock(180.seconds))
        assertEquals("3:00", formatClock(179.seconds + 1.milliseconds))
        assertEquals("1:00:00", formatClock(60.minutes))
        assertEquals("2:05:09", formatClock(125.minutes + 9.seconds))
        assertEquals("0:10", formatClock(10.seconds))
    }

    @Test
    fun `a clock shows tenths below ten seconds and zero only at the end`() {
        assertEquals("0:09.9", formatClock(9_999.milliseconds))
        assertEquals("0:09.4", formatClock(9_400.milliseconds))
        assertEquals("0:00.1", formatClock(1.milliseconds))
        assertEquals("0:00", formatClock(Duration.ZERO))
    }
}
