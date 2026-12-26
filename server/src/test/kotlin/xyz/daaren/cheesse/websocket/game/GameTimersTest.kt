package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class GameTimersTest {
    private val locks = GameLocks()
    private val timers = GameTimers(locks)
    private val key = GameTimer(gameId = 1, GameTimer.Purpose.WHITE_FORFEIT)

    @AfterEach
    fun stopTimers() = timers.destroy()

    @Test
    fun `a timer cancelled while it waits for the lock does nothing`() =
        runBlocking {
            var ran = false
            locks.withLock(key.gameId) {
                timers.start(key, 10.milliseconds) { ran = true }
                delay(100.milliseconds)
                timers.cancel(key)
            }
            delay(100.milliseconds)
            assertEquals(false, ran)
        }

    @Test
    fun `starting a timer again replaces the previous one`() =
        runBlocking {
            val result = CompletableDeferred<String>()
            timers.start(key, 50.milliseconds) { result.complete("first") }
            timers.start(key, 100.milliseconds) { result.complete("second") }
            assertEquals("second", withTimeout(5.seconds) { result.await() })
        }

    @Test
    fun `a failing timer does not affect others`() =
        runBlocking {
            val done = CompletableDeferred<Unit>()
            timers.start(key, 10.milliseconds) { error("Expected by the test") }
            timers.start(GameTimer(gameId = 2, GameTimer.Purpose.WHITE_FORFEIT), 100.milliseconds) { done.complete(Unit) }
            withTimeout(5.seconds) { done.await() }
        }

    @Test
    fun `the remaining time is known until all timers of the game are cancelled`() {
        timers.start(key, 1.minutes) {}
        assertNotNull(timers.remaining(key))

        timers.cancelAll(key.gameId)

        assertNull(timers.remaining(key))
    }
}
