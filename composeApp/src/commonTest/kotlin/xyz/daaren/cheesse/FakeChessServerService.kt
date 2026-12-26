package xyz.daaren.cheesse

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import xyz.daaren.cheesse.api.CreateGameResponse
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.JoinGameResponse
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.GameSessionConnection

/** Answers every request at once, unless [connecting] is replaced by a deferred that the test completes later. */
class FakeChessServerService(
    private val connection: GameSessionConnection,
) : ChessServerService {
    var connecting = CompletableDeferred(Unit)

    override val serverUrl: StateFlow<String> = MutableStateFlow("http://localhost")

    override fun updateBaseUrl(url: String) = Unit

    /** Not cancellable, like a socket that opens just before the user cancels. */
    override suspend fun connectToGameSession(
        id: Long,
        playerToken: String,
    ): GameSessionConnection =
        withContext(NonCancellable) {
            connecting.await()
            connection
        }

    var requestedTimeControl: TimeControl? = null
        private set

    override suspend fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl?,
    ): CreateGameResponse {
        requestedTimeControl = timeControl
        return CreateGameResponse(gameId = 1, joinToken = "join", playerId = 1, playerToken = "player", color = PlayerColor.WHITE)
    }

    override suspend fun joinGame(token: String) =
        JoinGameResponse(gameId = 1, playerId = 2, playerToken = "player", color = PlayerColor.BLACK)
}
