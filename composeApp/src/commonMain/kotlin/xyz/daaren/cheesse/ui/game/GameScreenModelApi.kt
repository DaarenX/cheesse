package xyz.daaren.cheesse.ui.game

import cafe.adriel.voyager.core.model.ScreenModel
import kotlinx.coroutines.flow.StateFlow
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ClockReading
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.OpponentPresence
import xyz.daaren.cheesse.data.TakebackStatus
import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessMoveList
import xyz.daaren.cheesse.domain.chess.ChessPiece
import xyz.daaren.cheesse.domain.chess.ChessSquare

interface GameScreenModelApi : ScreenModel {
    val gameState: StateFlow<GameState>

    fun makeMove(moveUci: String)

    fun resign()

    /** Shows the position after [ply] half-moves without changing the game. */
    fun showPosition(ply: Int)

    /** Takes back the last half-move of a local game. While a past position is shown, it only returns to the game. */
    fun undo()

    /** Asks the opponent of an online game to take back the last own move. */
    fun requestTakeback()

    /** Answers the request of the opponent. */
    fun answerTakeback(accept: Boolean)

    /** [turn], [outcome] and [clock] always describe the game itself, everything on the board describes the shown position. */
    data class GameState(
        val piecePositions: List<Pair<ChessPiece, ChessSquare>>,
        val legalMoves: List<ChessMove>,
        val turn: PlayerColor,
        val capturedPieces: List<ChessPiece>,
        val outcome: GameOutcome? = null,
        val lastMove: ChessMove? = null,
        val checkedKingSquare: ChessSquare? = null,
        val connection: ConnectionState = ConnectionState.Connected,
        val opponent: OpponentPresence = OpponentPresence(),
        val canResign: Boolean = false,
        val clock: ClockReading? = null,
        val history: MoveHistoryState = MoveHistoryState(),
        val canUndo: Boolean = false,
        val takeback: TakebackStatus = TakebackStatus.NONE,
        val canRequestTakeback: Boolean = false,
    )

    data class MoveHistoryState(
        /** Every move of the game, including those after the shown position. */
        val moves: ChessMoveList = ChessMoveList(),
        /** The number of half-moves that lead to the shown position. */
        val shownPly: Int = 0,
        /** Whether the game has changed while the player looks at a past position. */
        val hasNewMoves: Boolean = false,
        /** Whether the last move led from the position shown before to this one, and should be animated. */
        val isStepForward: Boolean = true,
    ) {
        val latestPly: Int get() = moves.san.size
        val isLive: Boolean get() = shownPly == latestPly
    }
}
