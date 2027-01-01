package xyz.daaren.cheesse.ui.menu

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cheesse.composeapp.generated.resources.Res
import cheesse.composeapp.generated.resources.ic_copy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.ui.components.ButtonOptions
import xyz.daaren.cheesse.ui.components.ButtonVariant
import xyz.daaren.cheesse.ui.components.CheesseButton
import xyz.daaren.cheesse.ui.components.CheesseCard
import xyz.daaren.cheesse.ui.components.PulsingDot
import xyz.daaren.cheesse.ui.components.textClipEntry
import kotlin.time.Duration.Companion.seconds

@Composable
internal fun LobbyCard(
    lobby: HomeScreenModelApi.WaitingLobby,
    onCancel: () -> Unit,
) {
    CheesseCard(Modifier.fillMaxWidth()) {
        Text("Lobby ready", style = MaterialTheme.typography.titleLarge)
        Text(
            if (lobby.isOnlyOnThisDevice) {
                "Your server address only works on this device. Set the address others use in the settings to invite them."
            } else {
                "Send the link or the token to your opponent"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TokenChip(lobby.invite.token)
        CopyLinkButton(lobby.invite.toLink())
        LobbyStatus(lobby.isReconnecting)
        CheesseButton("Cancel", onCancel, Modifier.fillMaxWidth(), ButtonOptions(ButtonVariant.Outlined))
    }
}

@Composable
private fun TokenChip(token: String) {
    SelectionContainer {
        Text(
            text = token,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

/** Tells for a moment whether it worked. Browsers only allow access to the clipboard on secure pages. */
@Composable
private fun CopyLinkButton(link: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var feedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(feedback) {
        delay(FeedbackDuration)
        feedback = null
    }
    val copy: () -> Unit = {
        scope.launch {
            val isCopied = runCatching { clipboard.setClipEntry(textClipEntry(link)) }.isSuccess
            feedback = if (isCopied) "Link copied" else "Copying failed, please use the token"
        }
    }
    CheesseButton(feedback ?: "Copy link", copy, Modifier.fillMaxWidth(), ButtonOptions(icon = Res.drawable.ic_copy))
}

private val FeedbackDuration = 2.seconds

@Composable
private fun LobbyStatus(isReconnecting: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PulsingDot(if (isReconnecting) colors.error else colors.primary)
        AnimatedContent(isReconnecting) { reconnecting ->
            Text(
                if (reconnecting) "Reconnecting…" else "Waiting for opponent…",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
