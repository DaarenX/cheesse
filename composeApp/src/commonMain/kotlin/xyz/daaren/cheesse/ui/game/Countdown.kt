package xyz.daaren.cheesse.ui.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark

private val UpdateInterval = 100.milliseconds

/** The time left until [deadline]. Only the composable that reads the value recomposes with it. */
@Composable
internal fun rememberCountdown(deadline: TimeMark?): State<Duration?> =
    produceState(deadline?.remaining(), deadline) {
        value = deadline?.remaining()
        if (deadline == null) return@produceState
        do {
            value = deadline.remaining()
            delay(UpdateInterval)
        } while (deadline.hasNotPassedNow())
        value = Duration.ZERO
    }

/** Rounds up, so that 0:00 is only shown when the time is over. */
internal fun formatCountdown(remaining: Duration): String {
    val seconds = (remaining + 1.seconds - 1.milliseconds).coerceAtLeast(Duration.ZERO).inWholeSeconds
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

private fun TimeMark.remaining(): Duration = -elapsedNow()
