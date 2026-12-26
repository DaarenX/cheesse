package xyz.daaren.cheesse.ui.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import cafe.adriel.voyager.kodein.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cheesse.composeapp.generated.resources.Res
import cheesse.composeapp.generated.resources.ic_flag
import cheesse.composeapp.generated.resources.screen_rotation_alt
import org.jetbrains.compose.resources.painterResource
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.ui.BackInterceptor
import xyz.daaren.cheesse.ui.components.CheeseHolesBackground
import xyz.daaren.cheesse.ui.components.CheesseTopBar

class GameScreen(
    val gameSession: GameSession,
) : BackInterceptor {
    private val exit = GameExit()
    private val isOnline = gameSession !is OfflineGameSession

    override fun allowsBack(): Boolean = exit.request()

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = rememberScreenModel<GameSession, GameScreenModelApi>(arg = gameSession)
        val gameState by viewModel.gameState.collectAsState()
        var rotation by remember { mutableStateOf(gameSession.playerColor) }

        SideEffect { exit.needsConfirmation = isOnline && gameState.isRunning() }
        GamePrompts(gameState, exit, GamePromptActions(viewModel::resign, onLeave = { navigator.pop() }))
        Box {
            CheeseHolesBackground()
            Scaffold(
                topBar = {
                    GameTopBar(gameState.canResign, onBack = { if (exit.request()) navigator.pop() }) {
                        RotateBoardButton(rotation) { rotation = rotation.opposite() }
                    }
                },
                containerColor = Color.Transparent,
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    GameBody(GameBodyState(gameState, rotation, gameSession.playerColor.takeIf { isOnline }), viewModel::makeMove)
                    ReconnectingBanner(gameState, Modifier.align(Alignment.TopCenter))
                }
            }
        }
    }

    @Composable
    private fun GameTopBar(
        canResign: Boolean,
        onBack: () -> Unit,
        rotateButton: @Composable () -> Unit,
    ) {
        CheesseTopBar(if (isOnline) "Online game" else "Local game", onBack) {
            if (isOnline) ResignButton(canResign) { exit.request() }
            rotateButton()
        }
    }
}

private fun GameScreenModelApi.GameState.isRunning() = outcome == null && connection !is ConnectionState.Closed

@Composable
private fun ResignButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick, enabled = enabled) {
        Icon(painterResource(Res.drawable.ic_flag), contentDescription = "Resign")
    }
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
