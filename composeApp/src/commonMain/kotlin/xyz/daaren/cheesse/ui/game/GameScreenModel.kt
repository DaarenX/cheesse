package xyz.daaren.cheesse.ui.game

import cafe.adriel.voyager.core.model.screenModelScope
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.GameSessionState
import xyz.daaren.cheesse.domain.chess.ChessBoardState
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessMove
import xyz.daaren.cheesse.domain.chess.DefaultChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.toOutcome

class GameScreenModel(
    private val gameSession: GameSession,
    private val chessEngineAdapter: ChessEngineAdapter = DefaultChessEngineAdapter(),
) : GameScreenModelApi {
    override val gameState = MutableStateFlow(buildGameState(gameSession.state.value))

    init {
        screenModelScope.launch {
            gameSession.state.collect { gameState.value = buildGameState(it) }
        }
    }

    override fun makeMove(moveUci: String) {
        if (gameState.value.legalMoves.none { it.uci == moveUci }) {
            logger.warn("Ignored move $moveUci because it is not legal now")
            return
        }
        gameSession.sendMove(moveUci)
        gameState.value = buildGameState(gameSession.state.value)
    }

    override fun resign() {
        if (gameState.value.canResign) gameSession.resign()
    }

    override fun onDispose() {
        gameSession.close()
        super.onDispose()
    }

    private fun buildGameState(session: GameSessionState): GameScreenModelApi.GameState {
        val board = chessEngineAdapter.getBoardState(session.history)
        val outcome = session.outcome ?: board.gameResult.toOutcome()
        return GameScreenModelApi.GameState(
            piecePositions = board.piecePositions,
            legalMoves = board.playableMoves(session),
            turn = board.turn,
            capturedPieces = board.capturedPieces,
            outcome = outcome,
            lastMove = board.lastMove,
            checkedKingSquare = board.checkedKingSquare,
            connection = session.connection,
            opponent = session.opponent,
            canResign = session.supportsResigning && session.connection == ConnectionState.Connected && outcome == null,
            clock = session.clock,
        )
    }

    private fun ChessBoardState.playableMoves(session: GameSessionState): List<ChessMove> {
        val canPlay = session.outcome == null && session.connection == ConnectionState.Connected && gameSession.isTurnAllowed(turn)
        return if (canPlay) legalMoves else emptyList()
    }
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.ui.game.GameScreenModel")
