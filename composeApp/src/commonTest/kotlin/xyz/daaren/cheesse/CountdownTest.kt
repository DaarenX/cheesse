package xyz.daaren.cheesse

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
}
