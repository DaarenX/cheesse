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
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xyz.daaren.cheesse.PROTOCOL_VERSION
import xyz.daaren.cheesse.PROTOCOL_VERSION_PARAMETER
import xyz.daaren.cheesse.api.CreateGameRequest
import xyz.daaren.cheesse.api.CreateGameResponse
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.JoinGameRequest
import xyz.daaren.cheesse.api.JoinGameResponse
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.data.settings.SettingsRepository
import xyz.daaren.cheesse.network.KtorGameSocketConnector
import xyz.daaren.cheesse.network.createHttpClient

interface ChessServerService {
    /** The default until the saved address is loaded, so only use it for display. */
    val serverUrl: StateFlow<String>

    /** Waits until the saved address is loaded. */
    suspend fun configuredServerUrl(): String

    /** Uses and saves another server. [url] has to come from [parseServerUrl]. Games on the previous server lose their connection. */
    suspend fun updateBaseUrl(url: String)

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

class ChessServerServiceImpl(
    private val settings: SettingsRepository,
) : ChessServerService {
    private val _serverUrl = MutableStateFlow(DEFAULT_SERVER_URL)
    override val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val access = Mutex()

    /** Null until the saved address is loaded. Only used while holding [access]. */
    private var server: Server? = null

    init {
        repositoryScope.launch { server() }
    }

    override suspend fun configuredServerUrl(): String = server().url

    override suspend fun updateBaseUrl(url: String) {
        val previous = server()
        if (previous.url == url) return
        access.withLock { use(url) }
        previous.httpClient.close()
        settings.saveServerUrl(url)
    }

    private suspend fun server(): Server = access.withLock { server ?: use(settings.serverUrl() ?: DEFAULT_SERVER_URL) }

    private fun use(url: String): Server {
        _serverUrl.value = url
        return Server(url, createHttpClient(url)).also { server = it }
    }

    override suspend fun connectToGameSession(
        id: Long,
        playerToken: String,
    ): GameSessionConnection {
        val (url, httpClient) = server()
        val baseUrl = url.replaceFirst("http", "ws")
        val query = "playerToken=$playerToken&$PROTOCOL_VERSION_PARAMETER=$PROTOCOL_VERSION"
        val connector = KtorGameSocketConnector(httpClient, "$baseUrl/ws/game-session/$id?$query")
        return ReconnectingGameConnection(connector, repositoryScope).also { it.open() }
    }

    override suspend fun createGame(
        color: GameColorPreference,
        timeControl: TimeControl?,
    ): CreateGameResponse =
        server()
            .httpClient
            .post("/games") {
                contentType(ContentType.Application.Json)
                setBody(CreateGameRequest(color, timeControl))
            }.body()

    override suspend fun joinGame(token: String): JoinGameResponse =
        server()
            .httpClient
            .post("/games/join") {
                contentType(ContentType.Application.Json)
                setBody(JoinGameRequest(token))
            }.body()

    private data class Server(
        val url: String,
        val httpClient: HttpClient,
    )
}
