package xyz.daaren.cheesse.ui.game.board

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessSquare

/** What the player can do on the board right now. */
internal class BoardInput(
    val legalMoves: List<ChessMove>,
    val layout: BoardLayout,
    val onMove: (String) -> Unit,
)

/** UI-only state of the board that does not belong in the ScreenModel. Players move by dragging or by clicking two squares. */
internal class BoardInteractionState {
    var selected by mutableStateOf<ChessSquare?>(null)
        private set
    var pendingPromotion by mutableStateOf<String?>(null)
    var localDrop by mutableStateOf<LocalDrop?>(null)
        private set
    private var selectedBeforeDrag: ChessSquare? = null

    fun dragHandler(input: BoardInput) =
        PieceDragHandler(
            canDrag = { square -> input.legalMoves.any { it.from == square } },
            onPickUp = {
                selectedBeforeDrag = selected
                selected = it
            },
            onRelease = { from, drag ->
                selected = null
                drag != null && drop(DroppedPiece(from, drag), input)
            },
        )

    fun click(
        square: ChessSquare,
        input: BoardInput,
    ) {
        val decision = resolveClick(input.legalMoves, selected, square)
        selected = (decision as? ClickDecision.Select)?.square
        // The piece has to glide the whole way, even if the same move was dragged before.
        localDrop = null
        if (decision is ClickDecision.Move) play(decision.move, input.onMove)
    }

    /** Selections belong to one position. */
    fun positionChanged(lastMove: ChessMove?) {
        selected = null
        pendingPromotion = null
        if (localDrop?.uci != lastMove?.uci) localDrop = null
    }

    /** Returns true if the drop became a move. */
    private fun drop(
        piece: DroppedPiece,
        input: BoardInput,
    ): Boolean {
        val target = piece.targetSquare(input.layout) ?: return false
        if (target == piece.from) {
            // Mice move a little during a click, which already counts as a drag.
            selected = selectedBeforeDrag
            click(target, input)
            return false
        }
        val decision = resolveMove(input.legalMoves, piece.from, target)
        if (decision is MoveDecision.Play) localDrop = LocalDrop(decision.uci, piece.residual(target, input.layout))
        return play(decision, input.onMove)
    }

    private fun play(
        decision: MoveDecision,
        onMove: (String) -> Unit,
    ): Boolean {
        if (decision is MoveDecision.Promote) pendingPromotion = decision.baseUci
        if (decision is MoveDecision.Play) onMove(decision.uci)
        return decision is MoveDecision.Play
    }
}
