package xyz.daaren.cheesse.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.daaren.cheesse.data.ConnectionCloseReason
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.ui.components.ButtonOptions
import xyz.daaren.cheesse.ui.components.ButtonVariant
import xyz.daaren.cheesse.ui.components.CheesseButton
import xyz.daaren.cheesse.ui.components.CheesseDialog
import xyz.daaren.cheesse.ui.components.PulsingDot
import xyz.daaren.cheesse.ui.theme.PillShape

/** Lies on top of the game instead of pushing the board down. A finished game no longer needs the connection. */
@Composable
internal fun ReconnectingBanner(
    gameState: GameScreenModelApi.GameState,
    modifier: Modifier = Modifier,
) {
    val visible = gameState.connection == ConnectionState.Reconnecting && gameState.outcome == null
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        val colors = MaterialTheme.colorScheme
        Row(
            Modifier.background(colors.errorContainer, PillShape).padding(16.dp, 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PulsingDot(colors.error)
            Text("Reconnecting…", style = MaterialTheme.typography.labelLarge, color = colors.onErrorContainer)
        }
    }
}

/** Shown when reconnecting is pointless, because the server no longer accepts this player. */
@Composable
internal fun ConnectionLostPrompt(
    gameState: GameScreenModelApi.GameState,
    onBackToMenu: () -> Unit,
) {
    var dismissed by remember { mutableStateOf(false) }
    val rejected = gameState.connection == ConnectionState.Closed(ConnectionCloseReason.REJECTED)
    if (!rejected || dismissed || gameState.outcome != null) return
    CheesseDialog(title = "Connection lost", onDismissRequest = { dismissed = true }) {
        Text(
            "This game is no longer available on the server.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        CheesseButton("Back to menu", onBackToMenu, Modifier.fillMaxWidth())
        CheesseButton("View board", { dismissed = true }, Modifier.fillMaxWidth(), ButtonOptions(ButtonVariant.Text))
    }
}
