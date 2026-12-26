package xyz.daaren.cheesse.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.ui.game.board.Chessboard
import xyz.daaren.cheesse.ui.game.history.MoveHistoryPanel
import xyz.daaren.cheesse.ui.game.history.MoveHistoryStrip
import xyz.daaren.cheesse.ui.game.history.StripHeight

private val Gap = 12.dp
private val BarHeight = 64.dp
private val SidePanelWidth = 280.dp
private val MinBoardSize = 200.dp

internal class GameBodyActions(
    val onMove: (String) -> Unit,
    val onShowPosition: (Int) -> Unit,
)

internal data class GameBodyState(
    val gameState: GameScreenModelApi.GameState,
    val rotation: PlayerColor,
    val youColor: PlayerColor?,
)

/**
 * Board between two player bars with the moves below in portrait; board beside bars and moves when there is more width
 * than height. The [notices] never cover the board, because the player can still move.
 */
@Composable
internal fun GameBody(
    state: GameBodyState,
    actions: GameBodyActions,
    notices: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        if (maxWidth > maxHeight * 1.2f) {
            val boardSize = minOf(maxHeight, maxWidth - SidePanelWidth - Gap * 2).coerceAtLeast(MinBoardSize)
            Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2), verticalAlignment = Alignment.CenterVertically) {
                Chessboard(state.gameState, state.rotation, actions.onMove, Modifier.size(boardSize))
                PlayerBars(state, Modifier.width(SidePanelWidth).height(boardSize)) {
                    notices()
                    MoveHistoryPanel(state.gameState.history, actions.onShowPosition, Modifier.fillMaxWidth().weight(1f))
                }
            }
        } else {
            val boardSize = minOf(maxWidth, maxHeight - BarHeight * 2 - StripHeight - Gap * 3).coerceAtLeast(MinBoardSize)
            Column(Modifier.width(boardSize), Arrangement.spacedBy(Gap)) {
                PlayerBars(state) { Chessboard(state.gameState, state.rotation, actions.onMove, Modifier.size(boardSize)) }
                MoveHistoryStrip(state.gameState.history, actions.onShowPosition)
            }
            // On top of the opponent's bar or the space above it, so that the board does not move.
            Column(Modifier.align(Alignment.TopCenter), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally, notices)
        }
    }
}

/** The opponent's bar on top, your bar at the bottom, and [middle] in between. */
@Composable
private fun PlayerBars(
    state: GameBodyState,
    modifier: Modifier = Modifier,
    middle: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
        PlayerBar(playerBarState(state.rotation.opposite(), state.gameState, state.youColor))
        middle()
        PlayerBar(playerBarState(state.rotation, state.gameState, state.youColor))
    }
}

private fun Dp.coerceAtLeast(min: Dp): Dp = if (this < min) min else this
