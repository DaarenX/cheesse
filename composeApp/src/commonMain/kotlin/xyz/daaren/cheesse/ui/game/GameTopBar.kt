package xyz.daaren.cheesse.ui.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import cheesse.composeapp.generated.resources.Res
import cheesse.composeapp.generated.resources.ic_flag
import cheesse.composeapp.generated.resources.ic_undo
import cheesse.composeapp.generated.resources.screen_rotation_alt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.ui.components.CheesseTopBar

internal class GameTopBarActions(
    val onBack: () -> Unit,
    val onRotate: () -> Unit,
    val onResign: () -> Unit,
    val onUndo: () -> Unit,
)

@Composable
internal fun LocalGameTopBar(
    state: GameBodyState,
    actions: GameTopBarActions,
) {
    CheesseTopBar("Local game", actions.onBack) {
        ActionButton(Res.drawable.ic_undo, "Undo last move", state.gameState.canUndo, actions.onUndo)
        RotateBoardButton(state.rotation, actions.onRotate)
    }
}

@Composable
internal fun OnlineGameTopBar(
    state: GameBodyState,
    actions: GameTopBarActions,
) {
    CheesseTopBar("Online game", actions.onBack) {
        ActionButton(Res.drawable.ic_undo, "Request takeback", state.gameState.canRequestTakeback, actions.onUndo)
        ActionButton(Res.drawable.ic_flag, "Resign", state.gameState.canResign, actions.onResign)
        RotateBoardButton(state.rotation, actions.onRotate)
    }
}

@Composable
private fun ActionButton(
    icon: DrawableResource,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick, enabled = enabled) { Icon(painterResource(icon), contentDescription = description) }
}

@Composable
private fun RotateBoardButton(
    rotation: PlayerColor,
    onClick: () -> Unit,
) {
    val angle by animateFloatAsState(if (rotation == PlayerColor.WHITE) 0f else 180f)
    IconButton(onClick = onClick) {
        Icon(painterResource(Res.drawable.screen_rotation_alt), contentDescription = "Rotate board", Modifier.rotate(angle))
    }
}
