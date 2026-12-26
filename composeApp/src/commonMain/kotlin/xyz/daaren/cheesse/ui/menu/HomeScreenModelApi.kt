package xyz.daaren.cheesse.ui.menu

import cafe.adriel.voyager.core.model.ScreenModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.LobbyInvite
import xyz.daaren.cheesse.data.isOnThisDevice

interface HomeScreenModelApi : ScreenModel {
    val uiState: StateFlow<HomeUiState>
    val gameStartEvents: Flow<GameSession>

    fun createLocalGame()

    /** Without a [timeControl] the time is unlimited. */
    fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl? = null,
    )

    /** Accepts a join token or a lobby link. Links to another server need the consent of the player. */
    fun joinGame(input: String)

    /** Answers whether to switch to the unknown server of a link and join there. */
    fun answerUnknownServer(join: Boolean)

    fun dismissError()

    fun cancelWaiting()

    data class HomeUiState(
        val isLoading: Boolean = false,
        val waitingLobby: WaitingLobby? = null,
        val errorMessage: String? = null,
        /** An opened link leads to a server that the player has not confirmed yet. */
        val unknownServer: LobbyInvite? = null,
    )

    data class WaitingLobby(
        val gameId: Long,
        val playerToken: String,
        val invite: LobbyInvite,
        val isReconnecting: Boolean = false,
    ) {
        /** Whether nobody else can reach the server under the address in the link. */
        val isOnlyOnThisDevice: Boolean get() = isOnThisDevice(invite.server)
    }
}
