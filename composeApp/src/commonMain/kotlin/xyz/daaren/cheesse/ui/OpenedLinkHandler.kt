package xyz.daaren.cheesse.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.navigator.Navigator
import org.kodein.di.compose.rememberInstance
import xyz.daaren.cheesse.data.LobbyLinks
import xyz.daaren.cheesse.ui.components.ButtonOptions
import xyz.daaren.cheesse.ui.components.ButtonVariant
import xyz.daaren.cheesse.ui.components.CheesseButton
import xyz.daaren.cheesse.ui.components.CheesseDialog
import xyz.daaren.cheesse.ui.menu.HomeScreen

/** The home screen uses opened lobby links. This leads there from any other screen, but never out of a game without asking. */
@Composable
internal fun OpenedLinkHandler(navigator: Navigator) {
    val links: LobbyLinks by rememberInstance()
    val link by links.pending.collectAsState()
    var isLeaving by remember(link) { mutableStateOf(false) }
    val screen = navigator.lastItem
    if (link == null || isLeaving || screen is HomeScreen) return
    if (screen is BackInterceptor) {
        val leave = {
            isLeaving = true
            // A running online game asks whether to resign. The link is used once the player is back in the menu.
            if (screen.allowsBack()) navigator.popUntilRoot()
        }
        LinkDuringGameDialog(leave, links::discard)
    } else {
        LaunchedEffect(link) { navigator.popUntilRoot() }
    }
}

@Composable
private fun LinkDuringGameDialog(
    onLeave: () -> Unit,
    onStay: () -> Unit,
) {
    CheesseDialog(title = "Join another game?", onDismissRequest = onStay) {
        Text(
            "You opened a lobby link. To join that game, you have to leave this one.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        CheesseButton("Leave this game", onLeave, Modifier.fillMaxWidth())
        CheesseButton("Keep playing", onStay, Modifier.fillMaxWidth(), ButtonOptions(ButtonVariant.Text))
    }
}
