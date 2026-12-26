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

    private val sockets = mutableListOf<TestSocket>()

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

    protected fun connect(
        gameId: Long,
        playerToken: String,
    ): TestSocket = connect(gamePath(gameId, playerToken))
}
