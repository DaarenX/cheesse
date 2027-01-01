package xyz.daaren.cheesse.ui.game

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.GameSessionState
import xyz.daaren.cheesse.data.TakebackStatus
import xyz.daaren.cheesse.data.UndoableSession
import xyz.daaren.cheesse.domain.chess.ChessBoardState
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.toOutcome

/** Combines the state of a session with the position that the player looks at. */
internal class GameStateFactory(
    private val gameSession: GameSession,
    private val chessEngineAdapter: ChessEngineAdapter,
) {
    /** The live game does not change while the player browses, and replaying long games takes time. */
    private var latest: Pair<ChessGameHistory, ChessBoardState>? = null

    fun create(
        session: GameSessionState,
        view: HistoryView,
    ): GameScreenModelApi.GameState {
        val live = liveBoard(view.live)
        val shown = if (view.isLive) live else chessEngineAdapter.getBoardState(view.position)
        val outcome = session.outcome ?: live.gameResult.toOutcome()
        val acceptsRequests = session.supportsRequests && session.connection == ConnectionState.Connected && outcome == null
        return GameScreenModelApi.GameState(
            piecePositions = shown.piecePositions,
            legalMoves = if (view.isLive) live.playableMoves(session) else emptyList(),
            turn = live.turn,
            capturedPieces = shown.capturedPieces,
            outcome = outcome,
            lastMove = shown.lastMove,
            checkedKingSquare = shown.checkedKingSquare,
            connection = session.connection,
            opponent = session.opponent,
            canResign = acceptsRequests,
            clock = session.clock,
            history = GameScreenModelApi.MoveHistoryState(live.moves, view.ply, view.hasNewMoves, view.isStepForward),
            canUndo = gameSession is UndoableSession && view.live.movesUci.isNotEmpty(),
            takeback = session.takeback,
            canRequestTakeback = acceptsRequests && session.isTakebackPossible(view.live, live.turn),
        )
    }

    private fun GameSessionState.isTakebackPossible(
        game: ChessGameHistory,
        turn: PlayerColor,
    ): Boolean {
        val isRequestOpen = takeback == TakebackStatus.REQUESTED || takeback == TakebackStatus.OFFERED
        val hasOwnMove = game.halfMovesToTakeBack(isOwnTurn = turn == gameSession.playerColor) != null
        return !isRequestOpen && hasOwnMove && opponent.isConnected
    }

    private fun liveBoard(history: ChessGameHistory): ChessBoardState {
        latest?.let { (known, board) -> if (known == history) return board }
        return chessEngineAdapter.getBoardState(history).also { latest = history to it }
    }

    private fun ChessBoardState.playableMoves(session: GameSessionState): List<ChessMove> {
        val canPlay = session.outcome == null && session.connection == ConnectionState.Connected && gameSession.isTurnAllowed(turn)
        return if (canPlay) legalMoves else emptyList()
    }
}
