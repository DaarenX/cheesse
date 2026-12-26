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
    private val heartbeat: ConnectionHeartbeat,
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
            val watcher = launch { heartbeat.watch(connection) }
            write(session, connection)
            watcher.cancel()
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
            session.incomingText(connection).collect { connection.receive(it) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            connection.fail(exception)
        } finally {
            withContext(NonCancellable) { connection.leave() }
            connection.close(CloseStatus.NORMAL)
            logger.info("WebSocket disconnected {} status={}", connection.logLabel, connection.closeStatus.code)
        }
    }

    private suspend fun GameConnection.leave() =
        try {
            coordinator.disconnected(this)
        } catch (exception: Exception) {
            logger.error("Could not handle the disconnect {}", logLabel, exception)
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
    private fun WebSocketSession.incomingText(connection: GameConnection) =
        receive()
            .doOnNext { connection.noteActivity() }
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
        val frames =
            connection.outbound.map { frame ->
                when (frame) {
                    is OutboundFrame.Message -> session.textMessage(connection.encode(frame.message))
                    OutboundFrame.Ping -> session.pingMessage { it.wrap(ByteArray(0)) }
                }
            }
        session.send(frames.asFlux()).awaitSingleOrNull()
        session.close(connection.closeStatus).awaitSingleOrNull()
    }

    private fun GameConnection.encode(message: ServerMessage): String =
        codec.encode(message).also { logger.info("WebSocket sending {} payload={}", logLabel, it) }

    private val GameConnection.logLabel: String
        get() = "gameId=$gameId playerId=${participant.playerId} color=${participant.color} sessionId=$sessionId"
}
