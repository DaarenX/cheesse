package xyz.daaren.cheesse.ui.game.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import xyz.daaren.cheesse.ui.game.GameScreenModelApi.MoveHistoryState

internal val StripHeight = 40.dp

/** The numbered moves in two columns with the buttons below. For wide windows. */
@Composable
internal fun MoveHistoryPanel(
    history: MoveHistoryState,
    onShow: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.5.dp, colors.outlineVariant, shape)
            .padding(8.dp),
    ) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f), followShownMove(history)) {
            items(history.moves.rows()) { row ->
                PanelRow(row, history.shownPly, onShow)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            BackwardButtons(history, onShow)
            ForwardButtons(history, onShow)
        }
    }
}

@Composable
private fun PanelRow(
    row: MoveRow,
    shownPly: Int,
    onShow: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MoveNumber(row.number, Modifier.width(40.dp))
        MoveCell(row.white, shownPly, onShow, Modifier.weight(1f))
        MoveCell(row.black, shownPly, onShow, Modifier.weight(1f))
    }
}

/** All moves in a single scrolling line between the buttons. For narrow windows. */
@Composable
internal fun MoveHistoryStrip(
    history: MoveHistoryState,
    onShow: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.height(StripHeight), verticalAlignment = Alignment.CenterVertically) {
        BackwardButtons(history, onShow)
        LazyRow(Modifier.weight(1f), followShownMove(history), verticalAlignment = Alignment.CenterVertically) {
            items(history.moves.rows()) { row ->
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    MoveNumber(row.number)
                    MoveCell(row.white ?: ListedMove(0, "…"), history.shownPly, onShow)
                    row.black?.let { MoveCell(it, history.shownPly, onShow) }
                }
            }
        }
        ForwardButtons(history, onShow)
    }
}

/** Keeps the shown move visible, which is the newest one unless the player browses. */
@Composable
private fun followShownMove(history: MoveHistoryState): LazyListState {
    val listState = rememberLazyListState()
    LaunchedEffect(history.shownPly) {
        val row = history.moves.rowOf(history.shownPly)
        if (!listState.isFullyVisible(row)) listState.animateScrollToItem(row)
    }
    return listState
}

private fun LazyListState.isFullyVisible(index: Int): Boolean {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
    return item.offset >= layoutInfo.viewportStartOffset && item.offset + item.size <= layoutInfo.viewportEndOffset
}

@Composable
private fun MoveNumber(
    number: Int,
    modifier: Modifier = Modifier,
) = Text(
    "$number.",
    modifier.padding(horizontal = 4.dp),
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
)

/** Empty without a [move]. */
@Composable
private fun MoveCell(
    move: ListedMove?,
    shownPly: Int,
    onShow: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isShown = move?.ply == shownPly
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(if (isShown) colors.primaryContainer else Color.Transparent)
            .then(if (move == null) Modifier else Modifier.clickable { onShow(move.ply) })
            .semantics { selected = isShown }
            .padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        Text(
            move?.san.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            color = if (isShown) colors.onPrimaryContainer else colors.onSurface,
            maxLines = 1,
        )
    }
}
