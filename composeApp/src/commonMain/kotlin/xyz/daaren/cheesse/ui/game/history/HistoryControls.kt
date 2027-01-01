package xyz.daaren.cheesse.ui.game.history

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import cheesse.composeapp.generated.resources.Res
import cheesse.composeapp.generated.resources.ic_first
import cheesse.composeapp.generated.resources.ic_latest
import cheesse.composeapp.generated.resources.ic_next
import cheesse.composeapp.generated.resources.ic_previous
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import xyz.daaren.cheesse.ui.game.GameScreenModelApi.MoveHistoryState

/** The buttons that lead to earlier positions. */
@Composable
internal fun BackwardButtons(
    history: MoveHistoryState,
    onShow: (Int) -> Unit,
) {
    val canGoBack = history.shownPly > 0
    HistoryButton(Res.drawable.ic_first, "First position", canGoBack) { onShow(0) }
    HistoryButton(Res.drawable.ic_previous, "Previous move", canGoBack) { onShow(history.shownPly - 1) }
}

/** The buttons that lead to later positions. The last one stands out while there are moves the player has not seen. */
@Composable
internal fun ForwardButtons(
    history: MoveHistoryState,
    onShow: (Int) -> Unit,
) {
    HistoryButton(Res.drawable.ic_next, "Next move", !history.isLive) { onShow(history.shownPly + 1) }
    if (history.hasNewMoves) {
        IconButton(
            onClick = { onShow(history.latestPly) },
            modifier = Modifier.size(ButtonSize),
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
        ) {
            Icon(painterResource(Res.drawable.ic_latest), contentDescription = "Latest position, new moves")
        }
    } else {
        HistoryButton(Res.drawable.ic_latest, "Latest position", !history.isLive) { onShow(history.latestPly) }
    }
}

@Composable
private fun HistoryButton(
    icon: DrawableResource,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick, Modifier.size(ButtonSize), enabled) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

/** Steps through the positions with the arrow keys. Returns true if the event was used. */
internal fun MoveHistoryState.handleKey(
    event: KeyEvent,
    onShow: (Int) -> Unit,
): Boolean {
    val step =
        when (event.key) {
            Key.DirectionLeft -> -1
            Key.DirectionRight -> 1
            else -> return false
        }
    if (event.type == KeyEventType.KeyDown) onShow((shownPly + step).coerceIn(0, latestPly))
    return true
}

private val ButtonSize = 36.dp
