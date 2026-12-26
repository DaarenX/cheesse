package xyz.daaren.cheesse.ui.menu

import cafe.adriel.voyager.core.model.screenModelScope
import io.ktor.util.logging.KtorSimpleLogger
import io.ktor.util.logging.error
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OfflineGameSession

class HomeScreenModel(
    private val chessServerService: ChessServerService,
) : HomeScreenModelApi {
    private val pendingGame = PendingOnlineGame(chessServerService)
    private val internalUiState = MutableStateFlow(HomeScreenModelApi.HomeUiState())
    override val uiState = internalUiState.asStateFlow()

    private val internalGameStartEvents = MutableSharedFlow<GameSession>(extraBufferCapacity = 1)
    override val gameStartEvents = internalGameStartEvents.asSharedFlow()

    private var onlineGameJob: Job? = null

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
        OnlineSeat(response.gameId, response.playerToken, response.color, lobby)
    }

    override fun joinGame(token: String) {
        val sanitizedToken = token.trim()
        if (sanitizedToken.isBlank()) {
            internalUiState.update { it.copy(errorMessage = "Please enter a join token") }
            return
        }
        startOnlineGame("Could not join game") {
            val response = chessServerService.joinGame(sanitizedToken)
            OnlineSeat(response.gameId, response.playerToken, response.color)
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
        pendingGame.close()
    }

    private fun startOnlineGame(
        errorMessage: String,
        requestSeat: suspend () -> OnlineSeat,
    ) {
        stopWaiting()
        onlineGameJob =
            screenModelScope.launch {
                internalUiState.update { it.copy(isLoading = true, errorMessage = null) }
                try {
                    val seat = requestSeat()
                    waitForOpponent(pendingGame.connect(seat), seat.lobby)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    logger.error(errorMessage, exception)
                    showError(exception.asReadableMessage(errorMessage))
                }
            }
    }

    private suspend fun waitForOpponent(
        session: MultiplayerGameSession,
        lobby: HomeScreenModelApi.WaitingLobby?,
    ) {
        if (lobby != null) {
            internalUiState.update { it.copy(isLoading = false, waitingLobby = lobby) }
        }
        val started =
            pendingGame.awaitStart(session) { connection ->
                val isReconnecting = connection == ConnectionState.Reconnecting
                internalUiState.update { it.copy(waitingLobby = it.waitingLobby?.copy(isReconnecting = isReconnecting)) }
            }
        if (started == null) {
            stopWaiting()
            showError("Lost connection while waiting for opponent")
            return
        }
        internalUiState.update { it.copy(isLoading = false, errorMessage = null, waitingLobby = null) }
        internalGameStartEvents.emit(started)
    }

    private fun showError(message: String) =
        internalUiState.update { it.copy(isLoading = false, waitingLobby = null, errorMessage = message) }
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.ui.menu.HomeScreenModel")
