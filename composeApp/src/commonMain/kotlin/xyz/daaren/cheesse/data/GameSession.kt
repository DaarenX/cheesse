package xyz.daaren.cheesse.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.domain.chess.ChessMoveResult
import xyz.daaren.cheesse.domain.chess.DefaultChessEngineAdapter
import kotlin.time.TimeMark

/** A game as the player sees it, independent of where it is played. */
interface GameSession {
    val playerColor: PlayerColor
    val state: StateFlow<GameSessionState>

    fun isTurnAllowed(color: PlayerColor): Boolean

    /** Plays a legal move and updates [state] before it returns. */
    fun sendMove(moveUci: String)

    /** Asks the server to end the game as a loss. Local games cannot be resigned. */
    fun resign() = Unit

    /** Leaves the game. The session cannot be used afterwards. */
    fun close()
}

data class GameSessionState(
    val history: ChessGameHistory = ChessGameHistory(),
    /** Set when the server ended the game. Results on the board follow from [history]. */
    val outcome: GameOutcome? = null,
    /** False while an online game still waits for the opponent. */
    val isStarted: Boolean = true,
    val connection: ConnectionState = ConnectionState.Connected,
    val opponent: OpponentPresence = OpponentPresence(),
    /** Whether this is an online game on a server that knows how to resign and to take back moves. */
    val supportsRequests: Boolean = false,
    /** Null if the time is unlimited. */
    val clock: ClockReading? = null,
    val takeback: TakebackStatus = TakebackStatus.NONE,
)

/** A disconnected opponent loses at [forfeitAt], unless that is null. */
data class OpponentPresence(
    val isConnected: Boolean = true,
    val forfeitAt: TimeMark? = null,
)

/** A session in which the last move can be taken back without asking anyone. */
interface UndoableSession : GameSession {
    /** Removes the last half-move. Does nothing at the start position. */
    fun undo()
}

class OfflineGameSession(
    private val chessEngineAdapter: ChessEngineAdapter = DefaultChessEngineAdapter(),
    initialHistory: ChessGameHistory = ChessGameHistory(),
) : UndoableSession {
    private val _state = MutableStateFlow(GameSessionState(initialHistory))
    override val state = _state.asStateFlow()

    override val playerColor: PlayerColor = PlayerColor.WHITE

    override fun isTurnAllowed(color: PlayerColor): Boolean = true

    override fun sendMove(moveUci: String) {
        val result = chessEngineAdapter.applyMove(_state.value.history, moveUci)
        if (result is ChessMoveResult.Success) {
            _state.update { it.copy(history = result.history) }
        }
    }

    override fun undo() = _state.update { it.copy(history = it.history.withoutLastMove()) }

    override fun close() = Unit
}
