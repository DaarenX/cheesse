package xyz.daaren.cheesse.ui.game

import cafe.adriel.voyager.core.model.screenModelScope
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.TakebackNegotiation
import xyz.daaren.cheesse.data.TakebackStatus
import xyz.daaren.cheesse.data.UndoableSession
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.DefaultChessEngineAdapter

class GameScreenModel(
    private val gameSession: GameSession,
    chessEngineAdapter: ChessEngineAdapter = DefaultChessEngineAdapter(),
) : GameScreenModelApi {
    private val states = GameStateFactory(gameSession, chessEngineAdapter)
    private val view = MutableStateFlow(HistoryView(gameSession.state.value.history))
    override val gameState = MutableStateFlow(states.create(gameSession.state.value, view.value))

    init {
        screenModelScope.launch { gameSession.state.collect { refresh() } }
    }

    override fun makeMove(moveUci: String) {
        if (gameState.value.legalMoves.none { it.uci == moveUci }) {
            logger.warn("Ignored move $moveUci because it is not legal now")
            return
        }
        gameSession.sendMove(moveUci)
        refresh()
    }

    override fun resign() {
        if (gameState.value.canResign) gameSession.resign()
    }

    override fun showPosition(ply: Int) {
        view.update { it.show(ply) }
        refresh()
    }

    override fun undo() {
        if (!view.value.isLive) return showPosition(gameState.value.history.latestPly)
        (gameSession as? UndoableSession)?.undo()
        refresh()
    }

    override fun requestTakeback() {
        if (gameState.value.canRequestTakeback) (gameSession as? TakebackNegotiation)?.requestTakeback()
    }

    override fun answerTakeback(accept: Boolean) {
        if (gameState.value.takeback == TakebackStatus.OFFERED) (gameSession as? TakebackNegotiation)?.answerTakeback(accept)
    }

    override fun onDispose() {
        gameSession.close()
        super.onDispose()
    }

    private fun refresh() {
        view.update { it.follow(gameSession.state.value.history) }
        gameState.update { states.create(gameSession.state.value, view.value) }
    }
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.ui.game.GameScreenModel")
