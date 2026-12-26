package xyz.daaren.cheesse.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import xyz.daaren.cheesse.data.TakebackStatus
import xyz.daaren.cheesse.ui.components.StatusBanner
import xyz.daaren.cheesse.ui.components.StatusBannerColors
import kotlin.time.Duration.Companion.seconds

private val ResultDuration = 4.seconds

/** Narrow enough for both answers beside the question in the side panel. */
private val AnswerPadding = PaddingValues(horizontal = 10.dp)

/** The state of a takeback request, as either player sees it. It never blocks the board. */
@Composable
internal fun TakebackPrompt(
    status: TakebackStatus,
    onAnswer: (Boolean) -> Unit,
) {
    AnimatedVisibility(status == TakebackStatus.OFFERED, enter = fadeIn(), exit = fadeOut()) { TakebackQuestion(onAnswer) }
    when (status) {
        TakebackStatus.NONE, TakebackStatus.OFFERED -> Unit
        TakebackStatus.REQUESTED -> TakebackBanner("Takeback requested…", isOngoing = true)
        TakebackStatus.ACCEPTED -> TakebackResult("Takeback accepted")
        TakebackStatus.DECLINED -> TakebackResult("Takeback declined")
        TakebackStatus.UNAVAILABLE -> TakebackResult("Takeback not possible")
    }
}

@Composable
private fun TakebackQuestion(onAnswer: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerHigh,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Allow takeback?", style = MaterialTheme.typography.titleSmall, maxLines = 1)
            TextButton(
                { onAnswer(true) },
                contentPadding = AnswerPadding,
            ) { Text("Accept", color = colors.onPrimaryContainer, maxLines = 1) }
            TextButton(
                { onAnswer(false) },
                contentPadding = AnswerPadding,
            ) { Text("Decline", color = colors.onSurfaceVariant, maxLines = 1) }
        }
    }
}

@Composable
private fun TakebackResult(text: String) {
    var isVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(ResultDuration)
        isVisible = false
    }
    AnimatedVisibility(isVisible, exit = fadeOut()) { TakebackBanner(text, isOngoing = false) }
}

@Composable
private fun TakebackBanner(
    text: String,
    isOngoing: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    StatusBanner(text, StatusBannerColors(colors.tertiaryContainer, colors.onTertiaryContainer, colors.tertiary), isOngoing)
}
