package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.reactor.asFlux
import kotlinx.coroutines.reactor.awaitSingleOrNull
import kotlinx.coroutines.reactor.mono
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.reactive.socket.CloseStatus
import org.springframework.web.reactive.socket.WebSocketHandler
import org.springframework.web.reactive.socket.WebSocketMessage
import org.springframework.web.reactive.socket.WebSocketSession
import reactor.core.publisher.Mono
import reactor.netty.channel.AbortedException
import xyz.daaren.cheesse.api.ServerMessage

/** Moves messages between a WebSocket and the [GameSessionCoordinator], and owns the lifetime of the socket. */
@Component
class GameSessionWebSocketHandler(
    private val authenticator: GameSessionAuthenticator,
    private val coordinator: GameSessionCoordinator,
    private val codec: GameMessageCodec,
) : WebSocketHandler {
    private val logger = LoggerFactory.getLogger(GameSessionWebSocketHandler::class.java)

    override fun handle(session: WebSocketSession): Mono<Void> = mono { serve(session) }.then()

    private suspend fun serve(session: WebSocketSession) {
        val connection =
            try {
                authenticator.authenticate(session)
            } catch (exception: SessionRejectedException) {
                logger.warn("Rejected websocket session: {}", exception.message)
                session.close(exception.status).awaitSingleOrNull()
                return
            }
        coroutineScope {
            val reader = launch { read(session, connection) }
            write(session, connection)
            reader.cancel()
        }
    }

    private suspend fun read(
        session: WebSocketSession,
        connection: GameConnection,
    ) {
        logger.info("WebSocket connected {}", connection.logLabel)
        try {
            coordinator.connected(connection)
            session.incomingText().collect { connection.receive(it) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            connection.fail(exception)
        } finally {
            withContext(NonCancellable) { coordinator.disconnected(connection) }
            connection.close(CloseStatus.NORMAL)
            logger.info("WebSocket disconnected {} status={}", connection.logLabel, connection.closeStatus.code)
        }
    }

    /** A client that vanishes without a close frame is part of normal operation, everything else is a bug. */
    private fun GameConnection.fail(exception: Exception) {
        if (AbortedException.isConnectionReset(exception)) {
            logger.info("WebSocket lost {}", logLabel)
        } else {
            logger.error("WebSocket failed {}", logLabel, exception)
        }
        close(CloseStatus.SERVER_ERROR)
    }

    /** The payload is read before the message leaves the publisher, because Netty releases its buffer afterwards. */
    private fun WebSocketSession.incomingText() =
        receive()
            .filter { it.type == WebSocketMessage.Type.TEXT }
            .map { it.payloadAsText }
            .asFlow()

    private suspend fun GameConnection.receive(payload: String) {
        logger.info("WebSocket received {} payload={}", logLabel, payload)
        val message = codec.decode(payload)
        if (message == null) {
            send(ServerMessage.Error("Invalid move payload. Expected JSON object: ${codec.moveExample}"))
            close(CloseStatus.BAD_DATA)
        } else {
            coordinator.received(this, message)
        }
    }

    private suspend fun write(
        session: WebSocketSession,
        connection: GameConnection,
    ) {
        val messages =
            connection.outbound.map { message ->
                val payload = codec.encode(message)
                logger.info("WebSocket sending {} payload={}", connection.logLabel, payload)
                session.textMessage(payload)
            }
        session.send(messages.asFlux()).awaitSingleOrNull()
        session.close(connection.closeStatus).awaitSingleOrNull()
    }

    private val GameConnection.logLabel: String
        get() = "gameId=$gameId playerId=${participant.playerId} color=${participant.color} sessionId=$sessionId"
}
