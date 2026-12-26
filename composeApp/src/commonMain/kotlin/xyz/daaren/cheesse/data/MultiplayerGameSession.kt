package xyz.daaren.cheesse.data

import io.ktor.util.logging.KtorSimpleLogger
import io.ktor.util.logging.error
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.chess.ChessGameHistory

/** An online game. Folds the messages of the server into [state], so that late observers miss nothing. */
class MultiplayerGameSession(
    override val playerColor: PlayerColor,
    private val connection: GameSessionConnection,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : GameSession {
    private val _state = MutableStateFlow(GameSessionState(isStarted = false))
    override val state = _state.asStateFlow()

    init {
        scope.launch { receiveMessages() }
    }

    override fun isTurnAllowed(color: PlayerColor): Boolean = color == playerColor

    override fun sendMove(moveUci: String) {
        // In this order, because the answer of the server may arrive on another thread and has to come last.
        _state.update { it.copy(history = it.history.withMove(moveUci)) }
        connection.send(ClientMessage.Move(moveUci))
    }

    override fun close() {
        connection.close()
        scope.cancel()
    }

    private suspend fun receiveMessages() {
        try {
            connection.messages.collect { message -> _state.update { it.receive(message) } }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.error("Lost connection to the game", exception)
            _state.update { it.copy(connection = ConnectionState.Closed) }
        }
    }
}

private fun GameSessionState.receive(message: ServerMessage): GameSessionState =
    when (message) {
        is ServerMessage.Move -> copy(history = message.toHistory())
        is ServerMessage.Snapshot -> copy(history = ChessGameHistory(message.startFen, message.movesUci), outcome = message.outcome)
        is ServerMessage.GameEnded -> copy(outcome = message.outcome)
        ServerMessage.GameStart -> copy(isStarted = true)
        is ServerMessage.Error, ServerMessage.Unknown -> this
    }

// Servers that predate history in ServerMessage.Move only send the FEN; repetition detection then starts there.
private fun ServerMessage.Move.toHistory(): ChessGameHistory =
    startFen?.let { ChessGameHistory(it, movesUci) } ?: ChessGameHistory(startFen = fen)

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.data.MultiplayerGameSession")
