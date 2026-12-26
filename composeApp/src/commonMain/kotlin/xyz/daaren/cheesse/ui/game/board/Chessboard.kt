package xyz.daaren.cheesse.ui.game.board

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessSquare
import xyz.daaren.cheesse.ui.game.GameScreenModelApi.GameState
import xyz.daaren.cheesse.ui.game.PromotionDialog
import xyz.daaren.cheesse.ui.game.PromotionRequest
import xyz.daaren.cheesse.ui.theme.CheesseTheme

/** The interactive board: squares, highlights, animated pieces, move hints and the promotion picker. */
@Composable
fun Chessboard(
    gameState: GameState,
    boardRotation: PlayerColor,
    onMove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val board = remember { BoardInteractionState() }
    PromotionPicker(board, gameState.turn, onMove)
    LaunchedEffect(gameState.piecePositions) { board.positionChanged(gameState.lastMove) }
    BoardFrame(modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val squareSize = maxWidth / 8
            val layout = BoardLayout(squareSize, with(LocalDensity.current) { squareSize.toPx() }, boardRotation)
            val highlights = BoardHighlights(gameState.lastMove, board.selected, gameState.checkedKingSquare)
            BoardBackground(highlights, boardRotation, Modifier.fillMaxSize())
            BoardCoordinates(boardRotation, Modifier.fillMaxSize())
            val input = BoardInput(gameState.legalMoves, layout, onMove)
            val handler = board.dragHandler(input)
            Box(Modifier.fillMaxSize().squareClicks(layout) { board.click(it, input) }) {
                piecePlacements(gameState, layout, board.localDrop).forEach { placement ->
                    key(placement.square) { BoardPiece(placement, layout, handler) }
                }
            }
            MoveHints(gameState.legalMoves.filter { it.from == board.selected }, boardRotation, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PromotionPicker(
    board: BoardInteractionState,
    color: PlayerColor,
    onMove: (String) -> Unit,
) {
    val baseUci = board.pendingPromotion ?: return
    PromotionDialog(
        request = PromotionRequest(baseUci, color),
        onSelect = { uci ->
            board.pendingPromotion = null
            onMove(uci)
        },
        onDismiss = { board.pendingPromotion = null },
    )
}

/** Reports clicks on any square. Pieces consume the pointer once they are dragged, so a drag is not a click. */
@Composable
private fun Modifier.squareClicks(
    layout: BoardLayout,
    onClick: (ChessSquare) -> Unit,
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    return pointerInput(layout) {
        detectTapGestures { position -> squareAt(position, layout.rotation, layout.squarePx)?.let { currentOnClick(it) } }
    }
}

@Composable
private fun BoardFrame(
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val outer = RoundedCornerShape(14.dp)
    Box(
        modifier
            .aspectRatio(1f)
            .shadow(10.dp, outer)
            .background(CheesseTheme.boardColors.frame, outer)
            .padding(6.dp)
            .clip(RoundedCornerShape(8.dp)),
        content = content,
    )
}
