package xyz.daaren.cheesse.ui.menu

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.ui.components.ButtonOptions
import xyz.daaren.cheesse.ui.components.ButtonVariant
import xyz.daaren.cheesse.ui.components.CheesseButton
import xyz.daaren.cheesse.ui.components.CheesseDialog
import xyz.daaren.cheesse.ui.components.SegmentedChoice

private val colorChoices =
    listOf(
        GameColorPreference.WHITE to "White",
        GameColorPreference.RANDOM to "Random",
        GameColorPreference.BLACK to "Black",
    )

private val timeChoices =
    listOf(
        null to "Unlimited",
        minutes(3, incrementSeconds = 2) to "3+2",
        minutes(5) to "5+0",
        minutes(10) to "10+0",
        minutes(15, incrementSeconds = 10) to "15+10",
    )

private fun minutes(
    initial: Long,
    incrementSeconds: Long = 0,
) = TimeControl(initialMs = initial * 60_000, incrementMs = incrementSeconds * 1_000)

@Composable
internal fun HomeDialogs(
    dialog: HomeDialog,
    uiState: HomeScreenModelApi.HomeUiState,
    screenModel: HomeScreenModelApi,
    onDialogChange: (HomeDialog) -> Unit,
) {
    val close = { onDialogChange(HomeDialog.None) }
    when (dialog) {
        HomeDialog.Create ->
            CreateGameDialog(close) { preference, timeControl ->
                close()
                screenModel.createGame(preference, timeControl)
            }
        HomeDialog.Join ->
            JoinGameDialog(uiState, screenModel) {
                if (uiState.isLoading) screenModel.cancelWaiting()
                close()
            }
        HomeDialog.None -> Unit
    }
    uiState.unknownServer?.let { UnknownServerDialog(it.server, screenModel::answerUnknownServer) }
}

/** Links can lead to any server, so the player has to agree before the app contacts it. */
@Composable
private fun UnknownServerDialog(
    server: String,
    onAnswer: (Boolean) -> Unit,
) {
    CheesseDialog(title = "Switch server?", onDismissRequest = { onAnswer(false) }) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Text("This lobby is on another server:", style = MaterialTheme.typography.bodyLarge, color = muted)
        Text(server, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "Only continue if you trust the person who sent you the link. The app will keep using this server.",
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            textAlign = TextAlign.Center,
        )
        CheesseButton("Switch and join", { onAnswer(true) }, Modifier.fillMaxWidth())
        CheesseButton("Cancel", { onAnswer(false) }, Modifier.fillMaxWidth(), ButtonOptions(ButtonVariant.Text))
    }
}

@Composable
private fun CreateGameDialog(
    onDismissRequest: () -> Unit,
    onCreate: (GameColorPreference, TimeControl?) -> Unit,
) {
    CheesseDialog(title = "New online game", onDismissRequest = onDismissRequest) {
        var preference by remember { mutableStateOf(GameColorPreference.RANDOM) }
        var timeControl by remember { mutableStateOf<TimeControl?>(null) }
        ChoiceLabel("Play as")
        SegmentedChoice(colorChoices, preference, { preference = it })
        ChoiceLabel("Time per player")
        SegmentedChoice(timeChoices, timeControl, { timeControl = it }, maxPerRow = 3)
        CheesseButton("Create game", { onCreate(preference, timeControl) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ChoiceLabel(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun JoinGameDialog(
    uiState: HomeScreenModelApi.HomeUiState,
    screenModel: HomeScreenModelApi,
    onDismissRequest: () -> Unit,
) {
    CheesseDialog(title = "Join a game", onDismissRequest = onDismissRequest) {
        var input by remember { mutableStateOf("") }
        val error = uiState.errorMessage
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                if (error != null) screenModel.dismissError()
            },
            label = { Text("Lobby link or join token") },
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        CheesseButton(
            label = if (uiState.isLoading) "Joining…" else "Join",
            onClick = { screenModel.joinGame(input) },
            modifier = Modifier.fillMaxWidth(),
            options = ButtonOptions(enabled = input.isNotBlank(), loading = uiState.isLoading),
        )
    }
}
