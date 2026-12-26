package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Identifies a timer. Every game has at most one per [purpose]. */
data class GameTimer(
    val gameId: Long,
    val purpose: Purpose,
) {
    enum class Purpose {
        WHITE_FORFEIT,
        BLACK_FORFEIT,
        CLOCK,
    }
}

/**
 * Runs actions later, unless they are cancelled before. Actions hold the lock of their game. If callers hold it too,
 * a cancelled timer is guaranteed not to run. Timers only exist in memory and end with the application.
 */
@Component
class GameTimers(
    private val locks: GameLocks,
) : DisposableBean {
    private val logger = LoggerFactory.getLogger(GameTimers::class.java)
    private val logFailure = CoroutineExceptionHandler { _, exception -> logger.error("A game timer failed", exception) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + logFailure)
    private val running = ConcurrentHashMap<GameTimer, RunningTimer>()

    /** Replaces the previous timer of the same kind. */
    fun start(
        timer: GameTimer,
        after: Duration,
        action: suspend () -> Unit,
    ) {
        val job = scope.launch(start = CoroutineStart.LAZY) { runLater(timer, after, action) }
        running.put(timer, RunningTimer(job, TimeSource.Monotonic.markNow() + after))?.job?.cancel()
        job.start()
    }

    fun cancel(timer: GameTimer) {
        running.remove(timer)?.job?.cancel()
    }

    fun cancelAll(gameId: Long) = GameTimer.Purpose.entries.forEach { cancel(GameTimer(gameId, it)) }

    /** Returns null if the timer is not running. */
    fun remaining(timer: GameTimer): Duration? = running[timer]?.let { -it.end.elapsedNow() }?.coerceAtLeast(Duration.ZERO)

    override fun destroy() = scope.cancel()

    private suspend fun runLater(
        timer: GameTimer,
        after: Duration,
        action: suspend () -> Unit,
    ) = coroutineScope {
        delay(after)
        locks.withLock(timer.gameId) {
            // The lock may be free without waiting, which would not notice a cancellation.
            ensureActive()
            // From here on it can no longer be cancelled, so an action may end the game and cancel all of its timers.
            running.remove(timer)
            action()
        }
    }

    private class RunningTimer(
        val job: Job,
        val end: TimeMark,
    )
}
