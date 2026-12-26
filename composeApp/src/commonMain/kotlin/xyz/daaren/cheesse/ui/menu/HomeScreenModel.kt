package xyz.daaren.cheesse.ui.menu

import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.JoinInput
import xyz.daaren.cheesse.data.LobbyInvite
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.data.parseJoinInput

class HomeScreenModel(
    private val chessServerService: ChessServerService,
) : HomeScreenModelApi {
    private val internalUiState = MutableStateFlow(HomeScreenModelApi.HomeUiState())
    override val uiState = internalUiState.asStateFlow()

    private val internalGameStartEvents = MutableSharedFlow<GameSession>(extraBufferCapacity = 1)
    override val gameStartEvents = internalGameStartEvents.asSharedFlow()

    private val launcher = OnlineGameLauncher(chessServerService, internalUiState, internalGameStartEvents::emit)

    override fun createLocalGame() {
        screenModelScope.launch {
            internalGameStartEvents.emit(OfflineGameSession())
        }
    }

    override fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl?,
    ) = launcher.launch(screenModelScope, "Could not create game") {
        val response = chessServerService.createGame(color, timeControl)
        val invite = LobbyInvite(response.joinToken, chessServerService.configuredServerUrl())
        val lobby = HomeScreenModelApi.WaitingLobby(response.gameId, response.playerToken, invite)
        OnlineSeat(response.gameId, response.playerToken, response.color, lobby)
    }

    override fun joinGame(input: String) {
        when (val target = parseJoinInput(input)) {
            is JoinInput.Token -> if (target.token.isEmpty()) showError("Please enter a join token") else join(target.token)
            is JoinInput.Invite -> screenModelScope.launch { open(target.invite) }
            JoinInput.Invalid -> showError("This is not a valid lobby link")
        }
    }

    override fun answerUnknownServer(join: Boolean) {
        val invite = uiState.value.unknownServer ?: return
        internalUiState.update { it.copy(unknownServer = null) }
        if (join) join(invite.token, invite.server)
    }

    override fun dismissError() {
        internalUiState.update { it.copy(errorMessage = null) }
    }

    override fun cancelWaiting() {
        launcher.cancel()
        internalUiState.update { it.copy(waitingLobby = null, isLoading = false) }
    }

    override fun onDispose() {
        launcher.cancel()
        super.onDispose()
    }

    private suspend fun open(invite: LobbyInvite) {
        when {
            invite == uiState.value.waitingLobby?.invite -> showError("This is your own lobby. Send the link to your opponent.")
            invite.server == chessServerService.configuredServerUrl() -> join(invite.token)
            else -> internalUiState.update { it.copy(unknownServer = invite) }
        }
    }

    /** Joining replaces an own lobby that is still waiting. */
    private fun join(
        token: String,
        newServer: String? = null,
    ) {
        cancelWaiting()
        launcher.launch(screenModelScope, "Could not join game") {
            newServer?.let { chessServerService.updateBaseUrl(it) }
            val response = chessServerService.joinGame(token)
            OnlineSeat(response.gameId, response.playerToken, response.color)
        }
    }

    private fun showError(message: String) = internalUiState.update { it.copy(errorMessage = message) }
}
