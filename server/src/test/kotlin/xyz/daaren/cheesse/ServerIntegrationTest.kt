package xyz.daaren.cheesse

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.testcontainers.postgresql.PostgreSQLContainer
import xyz.daaren.cheesse.api.ServerMessage
import java.util.concurrent.ConcurrentLinkedQueue

/** The container is a bean, so it lives as long as the cached Spring context that all test classes share. */
@TestConfiguration(proxyBeanMethods = false)
class PostgresTestConfiguration {
    @Bean
    @ServiceConnection
    fun postgres(): PostgreSQLContainer = PostgreSQLContainer("postgres:17-alpine")
}

/** Runs the whole server on a random port and closes every socket a test has opened. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration::class)
abstract class ServerIntegrationTest {
    @LocalServerPort
    private var port: Int = 0

    protected lateinit var api: GameApi

    private val sockets = ConcurrentLinkedQueue<TestSocket>()

    @BeforeEach
    fun createApi() {
        api = GameApi(port)
    }

    @AfterEach
    fun closeSockets() {
        sockets.forEach { it.abort() }
    }

    /** [path] is everything after `/ws/game-session/`. */
    protected fun connect(path: String): TestSocket = TestSocket.open(port, path).also { sockets.add(it) }

    /** Completes the handshake, but never reads, so it does not even answer pings. */
    protected fun connectWithoutReading(
        gameId: Long,
        playerToken: String,
    ): TestSocket {
        val path = "$gameId?playerToken=$playerToken&protocolVersion=$PROTOCOL_VERSION"
        return TestSocket.open(port, path, CollectingListener(isReading = false)).also { sockets.add(it) }
    }

    /** Connects like a current client. A null [protocolVersion] behaves like a client from before versioning. */
    protected fun connect(
        gameId: Long,
        playerToken: String,
        protocolVersion: Int? = PROTOCOL_VERSION,
    ): TestSocket {
        val version = protocolVersion?.let { "&protocolVersion=$it" }.orEmpty()
        return connect("$gameId?playerToken=$playerToken$version")
    }

    /** Connects white and black and waits until the game has started for both. */
    protected fun connectPlayers(
        game: StartedGame,
        protocolVersion: Int? = PROTOCOL_VERSION,
    ): ConnectedPlayers {
        val players =
            ConnectedPlayers(
                white = connect(game.id, game.white.playerToken, protocolVersion),
                black = connect(game.id, game.black.playerToken, protocolVersion),
            )
        players.forEach { it.await<ServerMessage.GameStart>() }
        return players
    }
}
