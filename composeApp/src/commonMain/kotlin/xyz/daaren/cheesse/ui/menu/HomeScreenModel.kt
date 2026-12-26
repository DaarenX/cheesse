package xyz.daaren.cheesse.ui.menu

import cafe.adriel.voyager.core.model.screenModelScope
import io.ktor.client.plugins.ResponseException
import io.ktor.util.logging.KtorSimpleLogger
import io.ktor.util.logging.error
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.GameSessionState
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OfflineGameSession

class HomeScreenModel(
    private val chessServerService: ChessServerService,
) : HomeScreenModelApi {
    private val internalUiState = MutableStateFlow(HomeScreenModelApi.HomeUiState())
    override val uiState = internalUiState.asStateFlow()

    private val internalGameStartEvents = MutableSharedFlow<GameSession>(extraBufferCapacity = 1)
    override val gameStartEvents = internalGameStartEvents.asSharedFlow()

    private var onlineGameJob: Job? = null

    /** Connected, but not handed over to the game screen yet. */
    private var waitingSession: MultiplayerGameSession? = null

    override fun createLocalGame() {
        screenModelScope.launch {
            internalGameStartEvents.emit(OfflineGameSession())
        }
    }

    override fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl?,
    ) = startOnlineGame("Could not create game") {
        val response = chessServerService.createGame(color, timeControl)
        val lobby = HomeScreenModelApi.WaitingLobby(response.gameId, response.playerToken, response.joinToken)
        Seat(response.gameId, response.playerToken, response.color, lobby)
    }

    override fun joinGame(token: String) {
        val sanitizedToken = token.trim()
        if (sanitizedToken.isBlank()) {
            internalUiState.update { it.copy(errorMessage = "Please enter a join token") }
            return
        }
        startOnlineGame("Could not join game") {
            val response = chessServerService.joinGame(sanitizedToken)
            Seat(response.gameId, response.playerToken, response.color)
        }
    }

    override fun dismissError() {
        internalUiState.update { it.copy(errorMessage = null) }
    }

    override fun cancelWaiting() {
        stopWaiting()
        internalUiState.update { it.copy(waitingLobby = null, isLoading = false) }
    }

    override fun onDispose() {
        stopWaiting()
        super.onDispose()
    }

    private fun stopWaiting() {
        onlineGameJob?.cancel()
        waitingSession?.close()
        waitingSession = null
    }

    private fun startOnlineGame(
        errorMessage: String,
        requestSeat: suspend () -> Seat,
    ) {
        stopWaiting()
        onlineGameJob =
            screenModelScope.launch {
                internalUiState.update { it.copy(isLoading = true, errorMessage = null) }
                try {
                    val seat = requestSeat()
                    waitForOpponent(connect(seat), seat.lobby)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    logger.error(errorMessage, exception)
                    showError(exception.asReadableMessage(errorMessage))
                }
            }
    }

    private suspend fun connect(seat: Seat): MultiplayerGameSession {
        val connection = chessServerService.connectToGameSession(seat.gameId, seat.playerToken)
        if (!currentCoroutineContext().isActive) {
            // Cancelled while the connection was opening, so nobody else can close it.
            connection.close()
        }
        currentCoroutineContext().ensureActive()
        return MultiplayerGameSession(seat.color, connection).also { waitingSession = it }
    }

    private suspend fun waitForOpponent(
        session: MultiplayerGameSession,
        lobby: HomeScreenModelApi.WaitingLobby?,
    ) {
        if (lobby != null) {
            internalUiState.update { it.copy(isLoading = false, waitingLobby = lobby) }
        }
        val state =
            session.state
                .onEach { showConnection(it.connection) }
                .first { it.isReadyToPlay || it.connection is ConnectionState.Closed }
        if (!state.isReadyToPlay) {
            stopWaiting()
            showError("Lost connection while waiting for opponent")
            return
        }
        waitingSession = null
        internalUiState.update { it.copy(isLoading = false, errorMessage = null, waitingLobby = null) }
        internalGameStartEvents.emit(session)
    }

    private fun showConnection(connection: ConnectionState) =
        internalUiState.update { ui ->
            ui.copy(waitingLobby = ui.waitingLobby?.copy(isReconnecting = connection == ConnectionState.Reconnecting))
        }

    /** A game can already be over when the player reconnects, and then never starts. */
    private val GameSessionState.isReadyToPlay: Boolean
        get() = isStarted || outcome != null

    private fun showError(message: String) =
        internalUiState.update { it.copy(isLoading = false, waitingLobby = null, errorMessage = message) }

    private class Seat(
        val gameId: Long,
        val playerToken: String,
        val color: PlayerColor,
        val lobby: HomeScreenModelApi.WaitingLobby? = null,
    )
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.ui.menu.HomeScreenModel")

private fun Throwable.asReadableMessage(defaultMessage: String): String =
    when (this) {
        is ResponseException -> "$defaultMessage (${response.status.value})"
        else -> message ?: defaultMessage
    }
