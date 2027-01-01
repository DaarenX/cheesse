package xyz.daaren.cheesse.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** An online game. Folds the messages of the server into [state], so that late observers miss nothing. */
class MultiplayerGameSession(
    override val playerColor: PlayerColor,
    private val connection: GameSessionConnection,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val timeSource: TimeSource = TimeSource.Monotonic,
) : TakebackNegotiation {
    private val _state = MutableStateFlow(GameSessionState(isStarted = false, connection = connection.state.value))
    override val state = _state.asStateFlow()

    /** The history without the own move that the server has not confirmed yet. Only the message collector uses it. */
    private var confirmedHistory = ChessGameHistory()

    init {
        scope.launch { connection.state.collect { current -> _state.update { it.copy(connection = current) } } }
        scope.launch { connection.messages.collect(::receive) }
    }

    override fun isTurnAllowed(color: PlayerColor): Boolean = color == playerColor

    override fun sendMove(moveUci: String) {
        if (connection.state.value != ConnectionState.Connected) return
        // Shown before it is sent, because the answer of the server may arrive on another thread and has to come last.
        // If the connection drops right here, the next snapshot corrects the history.
        _state.update { it.copy(history = it.history.withMove(moveUci)) }
        connection.send(ClientMessage.Move(moveUci))
    }

    override fun resign() {
        connection.send(ClientMessage.Resign)
    }

    override fun requestTakeback() {
        // Shown before it is sent, for the same reason as moves.
        _state.update { it.copy(takeback = TakebackStatus.REQUESTED) }
        val isSent = connection.send(ClientMessage.RequestTakeback)
        if (!isSent) _state.update { it.copy(takeback = TakebackStatus.UNAVAILABLE) }
    }

    override fun answerTakeback(accept: Boolean) {
        connection.send(ClientMessage.RespondTakeback(accept))
    }

    override fun close() {
        connection.close()
        scope.cancel()
    }

    private fun receive(message: ServerMessage) {
        _state.update { it.copy(takeback = it.takeback.after(message, playerColor)) }
        when (message) {
            is ServerMessage.Move -> confirm(message.toHistory(), message.clock)
            is ServerMessage.Snapshot -> {
                confirm(ChessGameHistory(message.startFen, message.movesUci), message.clock)
                // Older servers send no snapshot and close the connection when they receive an unknown message.
                _state.update { it.copy(outcome = message.outcome, opponent = message.opponentPresence(), supportsRequests = true) }
            }
            is ServerMessage.PlayerPresence -> if (message.color != playerColor) _state.update { it.copy(opponent = message.toPresence()) }
            is ServerMessage.GameEnded -> _state.update { it.copy(outcome = message.outcome, clock = it.clock?.stopped(message.outcome)) }
            ServerMessage.GameStart -> _state.update { it.copy(isStarted = true) }
            is ServerMessage.Error -> _state.update { it.copy(history = confirmedHistory) }
            is ServerMessage.TakebackRequested, is ServerMessage.TakebackResolved, ServerMessage.Unknown -> Unit
        }
    }

    private fun ServerMessage.Snapshot.opponentPresence() = OpponentPresence(opponentConnected ?: true, deadline(opponentForfeitInMs))

    private fun ServerMessage.PlayerPresence.toPresence() = OpponentPresence(connected, deadline(forfeitInMs))

    private fun deadline(inMs: Long?): TimeMark? = inMs?.let { timeSource.markNow() + it.milliseconds }

    /** Also takes back an own move that is not part of [history]. */
    private fun confirm(
        history: ChessGameHistory,
        clock: ClockState?,
    ) {
        confirmedHistory = history
        val reading = clock?.let { ClockReading(it, timeSource.markNow()) }
        _state.update { it.copy(history = history, clock = reading) }
    }
}

// Servers that predate history in ServerMessage.Move only send the FEN; repetition detection then starts there.
private fun ServerMessage.Move.toHistory(): ChessGameHistory =
    startFen?.let { ChessGameHistory(it, movesUci) } ?: ChessGameHistory(startFen = fen)
