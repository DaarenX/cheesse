package xyz.daaren.cheesse.data

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Exponential backoff with jitter, so that not all clients return at the same moment after a server restart. */
class ReconnectBackoff(
    private val random: Random = Random,
) {
    /** The first [attempt] is number 1. */
    fun delayBefore(attempt: Int): Duration {
        val doublings = (attempt - 1).coerceIn(0, MAX_DOUBLINGS)
        val longest = (INITIAL_DELAY * (1 shl doublings)).coerceAtMost(MAX_DELAY)
        return longest * (1 - JITTER * random.nextDouble())
    }

    private companion object {
        val INITIAL_DELAY = 1.seconds
        val MAX_DELAY = 10.seconds
        const val MAX_DOUBLINGS = 4
        const val JITTER = 0.25
    }
}
