package xyz.daaren.cheesse.ui.game

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import xyz.daaren.cheesse.ui.components.ButtonOptions
import xyz.daaren.cheesse.ui.components.ButtonVariant
import xyz.daaren.cheesse.ui.components.CheesseButton
import xyz.daaren.cheesse.ui.components.CheesseDialog

/** Decides whether the player may leave the game right away or has to confirm it first. */
@Stable
class GameExit {
    var needsConfirmation by mutableStateOf(false)
    private var isRequested by mutableStateOf(false)

    val isConfirming: Boolean get() = isRequested && needsConfirmation

    /** Returns true if the player may leave now. */
    fun request(): Boolean {
        isRequested = needsConfirmation
        return !needsConfirmation
    }

    fun dismiss() {
        isRequested = false
    }
}

class GameExitActions(
    val onResign: () -> Unit,
    val onLeave: () -> Unit,
    val onDismiss: () -> Unit,
)

/** Without a connection, or on an older server, players cannot resign. They may still leave. */
@Composable
internal fun GameExitDialog(
    canResign: Boolean,
    actions: GameExitActions,
) {
    CheesseDialog(title = if (canResign) "Resign this game?" else "Leave this game?", onDismissRequest = actions.onDismiss) {
        Text(
            if (canResign) "Your opponent wins." else "You cannot resign right now, and you cannot come back after leaving.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (canResign) {
            CheesseButton("Resign", actions.onResign, Modifier.fillMaxWidth())
        } else {
            CheesseButton("Leave", actions.onLeave, Modifier.fillMaxWidth())
        }
        CheesseButton("Keep playing", actions.onDismiss, Modifier.fillMaxWidth(), ButtonOptions(ButtonVariant.Text))
    }
}
