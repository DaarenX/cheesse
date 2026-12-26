package xyz.daaren.cheesse.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import xyz.daaren.cheesse.PROTOCOL_VERSION
import xyz.daaren.cheesse.PROTOCOL_VERSION_PARAMETER
import xyz.daaren.cheesse.api.CreateGameRequest
import xyz.daaren.cheesse.api.CreateGameResponse
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.JoinGameRequest
import xyz.daaren.cheesse.api.JoinGameResponse
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.network.KtorGameSocketConnector
import xyz.daaren.cheesse.network.createHttpClient

interface ChessServerService {
    val serverUrl: StateFlow<String>

    fun updateBaseUrl(url: String)

    /** Returns once the player is connected, and throws if the first attempt fails. */
    suspend fun connectToGameSession(
        id: Long,
        playerToken: String,
    ): GameSessionConnection

    /** Without a [timeControl] the time is unlimited. Older servers ignore it. */
    suspend fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl?,
    ): CreateGameResponse

    suspend fun joinGame(token: String): JoinGameResponse
}

class ChessServerServiceImpl : ChessServerService {
    private val _serverUrl = MutableStateFlow("http://127.0.0.1:8080")
    override val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private var httpClient: HttpClient = createHttpClient(_serverUrl.value)
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun updateBaseUrl(url: String) {
        val normalized = normalizeBaseUrl(url)
        _serverUrl.value = normalized
        httpClient.close()
        httpClient = createHttpClient(normalized)
    }

    override suspend fun connectToGameSession(
        id: Long,
        playerToken: String,
    ): GameSessionConnection {
        val baseUrl = _serverUrl.value.replaceFirst("http", "ws")
        val query = "playerToken=$playerToken&$PROTOCOL_VERSION_PARAMETER=$PROTOCOL_VERSION"
        val connector = KtorGameSocketConnector(httpClient, "$baseUrl/ws/game-session/$id?$query")
        return ReconnectingGameConnection(connector, repositoryScope).also { it.open() }
    }

    override suspend fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl?,
    ): CreateGameResponse =
        httpClient
            .post("/games") {
                contentType(ContentType.Application.Json)
                setBody(CreateGameRequest(color, timeControl))
            }.body()

    override suspend fun joinGame(token: String): JoinGameResponse =
        httpClient
            .post("/games/join") {
                contentType(ContentType.Application.Json)
                setBody(JoinGameRequest(token))
            }.body()

    private fun normalizeBaseUrl(url: String): String = url.trim().trimEnd('/')
}
