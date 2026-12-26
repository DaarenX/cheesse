package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import org.springframework.web.reactive.socket.CloseStatus
import org.springframework.web.reactive.socket.WebSocketSession
import org.springframework.web.util.UriComponentsBuilder
import xyz.daaren.cheesse.PROTOCOL_VERSION_PARAMETER
import xyz.daaren.cheesse.domain.game.GameService
import java.net.URI

class SessionRejectedException(
    val status: CloseStatus,
    message: String,
) : RuntimeException(message)

/** Turns a WebSocket handshake into a [GameConnection], or rejects it. */
@Component
class GameSessionAuthenticator(
    private val gameService: GameService,
) {
    suspend fun authenticate(session: WebSocketSession): GameConnection {
        val uri = session.handshakeInfo.uri
        val gameId =
            uri.path.substringAfterLast('/').toLongOrNull()
                ?: throw SessionRejectedException(CloseStatus.BAD_DATA, "Invalid game id in ${uri.path}")
        val playerToken =
            uri.queryParameter("playerToken")?.takeIf { it.isNotBlank() }
                ?: throw SessionRejectedException(CloseStatus.POLICY_VIOLATION, "Missing playerToken query parameter")
        val participant =
            gameService.authenticateParticipant(gameId, playerToken)
                ?: throw SessionRejectedException(CloseStatus.POLICY_VIOLATION, "Invalid player token for game $gameId")

        return GameConnection(session.id, participant, uri.queryParameter(PROTOCOL_VERSION_PARAMETER)?.toIntOrNull() ?: 1)
    }

    private fun URI.queryParameter(name: String): String? =
        UriComponentsBuilder
            .fromUri(this)
            .build()
            .queryParams
            .getFirst(name)
}
