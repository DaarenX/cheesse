package xyz.daaren.cheesse.ui.menu

import cafe.adriel.voyager.core.model.screenModelScope
import io.ktor.client.plugins.ResponseException
import io.ktor.util.logging.KtorSimpleLogger
import io.ktor.util.logging.error
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OfflineGameSession

class HomeScreenModel(
    private val chessServerService: ChessServerService,
) : HomeScreenModelApi {
    private val internalUiState = MutableStateFlow(HomeScreenModelApi.HomeUiState())
    override val uiState = internalUiState.asStateFlow()

    private val internalGameStartEvents = MutableSharedFlow<GameSession>(extraBufferCapacity = 1)
    override val gameStartEvents = internalGameStartEvents.asSharedFlow()

    private var waitForOpponentJob: Job? = null

    override fun createLocalGame() {
        screenModelScope.launch {
            internalGameStartEvents.emit(OfflineGameSession())
        }
    }

    override fun createGame(color: GameColorPreference) {
        screenModelScope.launch {
            internalUiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val createResponse = chessServerService.createGame(color)
                val connection = chessServerService.connectToGameSession(createResponse.gameId, createResponse.playerToken)
                internalUiState.update {
                    it.copy(
                        isLoading = false,
                        waitingLobby =
                            HomeScreenModelApi.WaitingLobby(
                                gameId = createResponse.gameId,
                                playerToken = createResponse.playerToken,
                                joinToken = createResponse.joinToken,
                            ),
                        errorMessage = null,
                    )
                }
                MultiplayerGameSession(
                    playerColor = createResponse.color,
                    connection = connection,
                )
            }.onSuccess { session ->
                startWaitingForOpponent(session)
            }.onFailure { exception ->
                logger.error("Could not create game", exception)
                internalUiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.asReadableMessage("Could not create game"),
                    )
                }
            }
        }
    }

    override fun joinGame(token: String) {
        val sanitizedToken = token.trim()
        if (sanitizedToken.isBlank()) {
            internalUiState.update {
                it.copy(errorMessage = "Please enter a join token")
            }
            return
        }

        screenModelScope.launch {
            internalUiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val joinResponse = chessServerService.joinGame(sanitizedToken)
                val connection = chessServerService.connectToGameSession(joinResponse.gameId, joinResponse.playerToken)
                MultiplayerGameSession(
                    playerColor = joinResponse.color,
                    connection = connection,
                )
            }.onSuccess { session ->
                startWaitingForOpponent(session)
            }.onFailure { exception ->
                logger.error("Could not join game", exception)
                internalUiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.asReadableMessage("Could not join game"),
                    )
                }
            }
        }
    }

    override fun dismissError() {
        internalUiState.update { it.copy(errorMessage = null) }
    }

    override fun cancelWaiting() {
        waitForOpponentJob?.cancel()
        internalUiState.update { it.copy(waitingLobby = null, isLoading = false) }
    }

    override fun onDispose() {
        waitForOpponentJob?.cancel()
        super.onDispose()
    }

    private fun startWaitingForOpponent(session: MultiplayerGameSession) {
        waitForOpponentJob =
            screenModelScope.launch {
                val state = session.state.first { it.isStarted || it.connection == ConnectionState.Closed }
                if (!state.isStarted) {
                    onWaitingForOpponentFailed()
                    return@launch
                }
                internalUiState.update { it.copy(isLoading = false, errorMessage = null, waitingLobby = null) }
                internalGameStartEvents.emit(session)
            }
    }

    private fun onWaitingForOpponentFailed() {
        internalUiState.update {
            it.copy(
                isLoading = false,
                waitingLobby = null,
                errorMessage = "Lost connection while waiting for opponent",
            )
        }
    }
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.ui.menu.HomeScreenModel")

private fun Throwable.asReadableMessage(defaultMessage: String): String =
    when (this) {
        is ResponseException -> "$defaultMessage (${response.status.value})"
        else -> message ?: defaultMessage
    }
