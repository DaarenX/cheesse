package xyz.daaren.cheesse.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** @property disconnectGrace how long a disconnected player may stay away before losing the game */
@ConfigurationProperties("cheesse.game")
data class GameProperties(
    val disconnectGrace: Duration = Duration.ofSeconds(60),
)

/**
 * @property pingInterval how often the server pings every client
 * @property idleTimeout how long a client may send nothing, not even a pong, before its connection is closed
 */
@ConfigurationProperties("cheesse.websocket")
data class WebSocketProperties(
    val pingInterval: Duration = Duration.ofSeconds(20),
    val idleTimeout: Duration = Duration.ofSeconds(45),
)
