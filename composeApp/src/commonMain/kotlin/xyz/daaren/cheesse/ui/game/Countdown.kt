package xyz.daaren.cheesse.ui.game

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ClockReading
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark

private val UpdateInterval = 50.milliseconds
private val LowTime = 10.seconds

/** Stays at zero until the server ends the game. */
@Composable
internal fun ClockText(
    clock: ClockReading,
    color: PlayerColor,
) {
    val text by rememberTicking(clock to color, { clock.isRunning(color) }) { formatClock(clock.remaining(color)) }
    val isLow by rememberTicking(clock to color, { clock.isRunning(color) }) { clock.remaining(color) < LowTime }
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
    )
}

@Composable
internal fun DisconnectedText(
    forfeitAt: TimeMark?,
    color: Color = MaterialTheme.colorScheme.error,
) {
    val text by rememberTicking(forfeitAt, { forfeitAt?.hasNotPassedNow() == true }) {
        forfeitAt?.let { "Disconnected · ${formatCountdown(-it.elapsedNow())}" } ?: "Disconnected"
    }
    Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
}

/** Evaluates [calculate] again and again while [isRunning]. Only its reader recomposes, and only when the result changes. */
@Composable
private fun <T> rememberTicking(
    key: Any?,
    isRunning: () -> Boolean,
    calculate: () -> T,
): State<T> =
    produceState(calculate(), key) {
        value = calculate()
        while (isRunning()) {
            delay(UpdateInterval)
            value = calculate()
        }
    }

/** Rounds up, so that 0:00 is only shown when the time is over. */
internal fun formatCountdown(remaining: Duration): String {
    val seconds = remaining.roundedUpTo(1.seconds)
    return "${seconds / 60}:${twoDigits(seconds % 60)}"
}

/** Like [formatCountdown], but with hours if there are any and with tenths below ten seconds. */
internal fun formatClock(remaining: Duration): String {
    if (remaining > Duration.ZERO && remaining < LowTime) {
        val tenths = remaining.roundedUpTo(100.milliseconds).coerceAtMost(99)
        return "0:0${tenths / 10}.${tenths % 10}"
    }
    val seconds = remaining.roundedUpTo(1.seconds)
    return if (seconds <
        3600
    ) {
        formatCountdown(remaining)
    } else {
        "${seconds / 3600}:${twoDigits(seconds / 60 % 60)}:${twoDigits(seconds % 60)}"
    }
}

private fun Duration.roundedUpTo(unit: Duration): Long {
    val unitMs = unit.inWholeMilliseconds
    return (inWholeMilliseconds.coerceAtLeast(0) + unitMs - 1) / unitMs
}

private fun twoDigits(number: Long): String = number.toString().padStart(2, '0')
