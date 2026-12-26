package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.springframework.stereotype.Component
import org.springframework.web.reactive.socket.CloseStatus
import xyz.daaren.cheesse.config.WebSocketProperties
import kotlin.time.Duration
import kotlin.time.toKotlinDuration

/** Finds connections that died without a close frame, which TCP alone may not notice for a long time. */
@Component
class ConnectionHeartbeat(
    properties: WebSocketProperties,
) {
    private val pingInterval = properties.pingInterval.toKotlinDuration()
    private val idleTimeout = properties.idleTimeout.toKotlinDuration()

    /** Pings the client until it has been silent for too long, and then closes the connection. */
    suspend fun watch(connection: GameConnection) =
        coroutineScope {
            val pings =
                launch {
                    while (true) {
                        delay(pingInterval)
                        connection.ping()
                    }
                }
            awaitSilence(connection)
            pings.cancel()
            connection.close(CloseStatus.GOING_AWAY)
        }

    private suspend fun awaitSilence(connection: GameConnection) {
        do {
            val remaining = idleTimeout - connection.idleTime
            delay(remaining)
        } while (remaining > Duration.ZERO)
    }
}
