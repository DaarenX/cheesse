package xyz.daaren.cheesse.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import xyz.daaren.cheesse.data.ConnectionCloseReason
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.ui.components.ButtonOptions
import xyz.daaren.cheesse.ui.components.ButtonVariant
import xyz.daaren.cheesse.ui.components.CheesseButton
import xyz.daaren.cheesse.ui.components.CheesseDialog
import xyz.daaren.cheesse.ui.components.StatusBanner
import xyz.daaren.cheesse.ui.components.StatusBannerColors

/** Lies on top of the game instead of pushing the board down. A finished game no longer needs the connection. */
@Composable
internal fun ReconnectingBanner(gameState: GameScreenModelApi.GameState) {
    val visible = gameState.connection == ConnectionState.Reconnecting && gameState.outcome == null
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        val colors = MaterialTheme.colorScheme
        StatusBanner("Reconnecting…", StatusBannerColors(colors.errorContainer, colors.onErrorContainer, colors.error), isOngoing = true)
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
