package xyz.daaren.cheesse.ui.game

import cafe.adriel.voyager.core.model.ScreenModel
import kotlinx.coroutines.flow.StateFlow
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ClockReading
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.OpponentPresence
import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.ChessPiece
import xyz.daaren.cheesse.domain.chess.ChessSquare

interface GameScreenModelApi : ScreenModel {
    val gameState: StateFlow<GameState>

    fun makeMove(moveUci: String)

    fun resign()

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
    )
}
