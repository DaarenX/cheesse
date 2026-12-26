package xyz.daaren.cheesse

import xyz.daaren.cheesse.data.ReconnectBackoff
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ReconnectBackoffTest {
    @Test
    fun `delays double from one second up to ten seconds`() {
        val backoff = ReconnectBackoff(NoJitter)

        val delays = (1..6).map { backoff.delayBefore(attempt = it) }

        assertEquals(listOf(1.seconds, 2.seconds, 4.seconds, 8.seconds, 10.seconds, 10.seconds), delays)
    }

    @Test
    fun `the delay stays at its maximum after very many attempts`() {
        assertEquals(10.seconds, ReconnectBackoff(NoJitter).delayBefore(attempt = 1_000))
    }

    @Test
    fun `jitter varies delays without exceeding them`() {
        val backoff = ReconnectBackoff(Random(1))

        val delays = List(100) { backoff.delayBefore(attempt = 5) }

        assertTrue(delays.all { it > 7.seconds && it <= 10.seconds })
        assertTrue(delays.distinct().size > 50)
    }
}

/** Always picks the longest delay. */
object NoJitter : Random() {
    override fun nextBits(bitCount: Int): Int = 0
}
