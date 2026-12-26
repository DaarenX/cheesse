package xyz.daaren.cheesse.ui.menu

import io.ktor.util.logging.KtorSimpleLogger
import io.ktor.util.logging.error
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.MultiplayerGameSession

/** Takes a seat in an online game, waits for the opponent and reports the progress in [uiState]. Only one game at a time. */
internal class OnlineGameLauncher(
    chessServerService: ChessServerService,
    private val uiState: MutableStateFlow<HomeScreenModelApi.HomeUiState>,
    private val onStart: suspend (GameSession) -> Unit,
) {
    private val pendingGame = PendingOnlineGame(chessServerService)
    private var job: Job? = null

    fun launch(
        scope: CoroutineScope,
        errorMessage: String,
        requestSeat: suspend () -> OnlineSeat,
    ) {
        cancel()
        job =
            scope.launch {
                uiState.update { it.copy(isLoading = true, errorMessage = null) }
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

    fun cancel() {
        job?.cancel()
        pendingGame.close()
    }

    private suspend fun waitForOpponent(
        session: MultiplayerGameSession,
        lobby: HomeScreenModelApi.WaitingLobby?,
    ) {
        if (lobby != null) uiState.update { it.copy(isLoading = false, waitingLobby = lobby) }
        val started =
            pendingGame.awaitStart(session) { connection ->
                val isReconnecting = connection == ConnectionState.Reconnecting
                uiState.update { it.copy(waitingLobby = it.waitingLobby?.copy(isReconnecting = isReconnecting)) }
            }
        if (started == null) {
            cancel()
            showError("Lost connection while waiting for opponent")
            return
        }
        uiState.update { it.copy(isLoading = false, errorMessage = null, waitingLobby = null) }
        onStart(started)
    }

    private fun showError(message: String) = uiState.update { it.copy(isLoading = false, waitingLobby = null, errorMessage = message) }
}

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.ui.menu.OnlineGameLauncher")
