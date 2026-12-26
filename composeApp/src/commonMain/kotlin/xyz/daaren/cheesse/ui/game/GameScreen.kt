package xyz.daaren.cheesse.ui.game

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import cafe.adriel.voyager.kodein.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.ui.BackInterceptor
import xyz.daaren.cheesse.ui.components.CheeseHolesBackground
import xyz.daaren.cheesse.ui.game.history.handleKey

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
        val leave: () -> Unit = { navigator.pop() }

        SideEffect { exit.needsConfirmation = isOnline && gameState.isRunning() }
        GamePrompts(gameState, exit, GamePromptActions(viewModel::resign, leave))
        val topBarActions =
            GameTopBarActions(
                onBack = { if (exit.request()) leave() },
                onRotate = { rotation = rotation.opposite() },
                onResign = { exit.request() },
                onUndo = if (isOnline) viewModel::requestTakeback else viewModel::undo,
            )
        GameContent(GameBodyState(gameState, rotation, gameSession.playerColor.takeIf { isOnline }), topBarActions, viewModel)
    }

    @Composable
    private fun GameContent(
        state: GameBodyState,
        topBarActions: GameTopBarActions,
        viewModel: GameScreenModelApi,
    ) {
        Box(Modifier.historyKeys(state.gameState.history, viewModel::showPosition)) {
            CheeseHolesBackground()
            Scaffold(
                topBar = { if (isOnline) OnlineGameTopBar(state, topBarActions) else LocalGameTopBar(state, topBarActions) },
                containerColor = Color.Transparent,
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    GameBody(state, GameBodyActions(viewModel::makeMove, viewModel::showPosition)) {
                        ReconnectingBanner(state.gameState)
                        TakebackPrompt(state.gameState.takeback, viewModel::answerTakeback)
                    }
                }
            }
        }
    }
}

private fun GameScreenModelApi.GameState.isRunning() = outcome == null && connection !is ConnectionState.Closed

/** Key events only reach focused elements, so the whole screen takes the focus when it opens. */
@Composable
private fun Modifier.historyKeys(
    history: GameScreenModelApi.MoveHistoryState,
    onShow: (Int) -> Unit,
): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return onKeyEvent { history.handleKey(it, onShow) }.focusRequester(focus).focusable()
}
