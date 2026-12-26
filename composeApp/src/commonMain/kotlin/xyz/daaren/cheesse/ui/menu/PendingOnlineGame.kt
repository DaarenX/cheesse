package xyz.daaren.cheesse.ui.menu

import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.GameSessionState
import xyz.daaren.cheesse.data.MultiplayerGameSession

/** The player's place in an online game. The [lobby] is only set for the player who created the game. */
internal class OnlineSeat(
    val gameId: Long,
    val playerToken: String,
    val color: PlayerColor,
    val lobby: HomeScreenModelApi.WaitingLobby? = null,
)

/** Owns the session of an online game until the game starts. */
internal class PendingOnlineGame(
    private val chessServerService: ChessServerService,
) {
    private var session: MultiplayerGameSession? = null

    suspend fun connect(seat: OnlineSeat): MultiplayerGameSession {
        val connection = chessServerService.connectToGameSession(seat.gameId, seat.playerToken)
        if (!currentCoroutineContext().isActive) {
            // Cancelled while the connection was opening, so nobody else can close it.
            connection.close()
        }
        currentCoroutineContext().ensureActive()
        return MultiplayerGameSession(seat.color, connection).also { session = it }
    }

    /** Hands [connected] over to the caller once the game starts. Returns null if the connection is lost for good. */
    suspend fun awaitStart(
        connected: MultiplayerGameSession,
        onConnectionChange: (ConnectionState) -> Unit,
    ): GameSession? {
        val state =
            connected.state
                .onEach { onConnectionChange(it.connection) }
                .first { it.isReadyToPlay || it.connection is ConnectionState.Closed }
        if (!state.isReadyToPlay) return null
        session = null
        return connected
    }

    fun close() {
        session?.close()
        session = null
    }

    /** A game can already be over when the player reconnects, and then never starts. */
    private val GameSessionState.isReadyToPlay: Boolean
        get() = isStarted || outcome != null
}

internal fun Throwable.asReadableMessage(defaultMessage: String): String =
    when (this) {
        is ResponseException ->
            when (response.status) {
                HttpStatusCode.NotFound -> "This lobby does not exist. Ask your opponent for a new link."
                HttpStatusCode.Conflict -> "This game already has two players"
                else -> "$defaultMessage (${response.status.value})"
            }
        else -> message ?: defaultMessage
    }
