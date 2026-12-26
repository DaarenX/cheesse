package xyz.daaren.cheesse.ui.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import xyz.daaren.cheesse.api.GameOutcome

internal class GamePromptActions(
    val onResign: () -> Unit,
    val onLeave: () -> Unit,
)

/** Every dialog that can appear on top of a game, except the choice of a promotion piece. */
@Composable
internal fun GamePrompts(
    gameState: GameScreenModelApi.GameState,
    exit: GameExit,
    actions: GamePromptActions,
) {
    if (exit.isConfirming) {
        val resign = {
            actions.onResign()
            exit.dismiss()
        }
        GameExitDialog(gameState.canResign, GameExitActions(resign, actions.onLeave, exit::dismiss))
    }
    GameOverPrompt(gameState.outcome, actions.onLeave)
    ConnectionLostPrompt(gameState, actions.onLeave)
}

@Composable
private fun GameOverPrompt(
    outcome: GameOutcome?,
    onBackToMenu: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(outcome) { visible = outcome != null }
    if (visible && outcome != null) {
        GameOverDialog(outcome, onBackToMenu, onDismiss = { visible = false })
    }
}
