package xyz.daaren.cheesse

import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody
import xyz.daaren.cheesse.api.CreateGameRequest
import xyz.daaren.cheesse.api.CreateGameResponse
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.GameResponse
import xyz.daaren.cheesse.api.JoinGameRequest
import xyz.daaren.cheesse.api.JoinGameResponse
import xyz.daaren.cheesse.api.TimeControl

/** Calls the REST endpoints of the server under test. */
class GameApi(
    port: Int,
) {
    val client: WebTestClient = WebTestClient.bindToServer().baseUrl("http://localhost:$port").build()

    fun createGame(
        color: GameColorPreference = GameColorPreference.WHITE,
        timeControl: TimeControl? = null,
    ): CreateGameResponse =
        post("/games", CreateGameRequest(color, timeControl))
            .expectStatus()
            .isCreated
            .expectBody<CreateGameResponse>()
            .returnResult()
            .responseBody!!

    fun joinGame(joinToken: String): JoinGameResponse =
        post("/games/join", JoinGameRequest(joinToken))
            .expectStatus()
            .isOk
            .expectBody<JoinGameResponse>()
            .returnResult()
            .responseBody!!

    fun getGame(id: Long): GameResponse =
        client
            .get()
            .uri("/games/$id")
            .exchange()
            .expectStatus()
            .isOk
            .expectBody<GameResponse>()
            .returnResult()
            .responseBody!!

    /** Creates a game and joins it: the creator plays white. */
    fun startGame(timeControl: TimeControl? = null): StartedGame {
        val white = createGame(timeControl = timeControl)
        return StartedGame(white, joinGame(white.joinToken))
    }

    fun post(
        uri: String,
        body: Any,
    ): WebTestClient.ResponseSpec =
        client
            .post()
            .uri(uri)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()
}

data class StartedGame(
    val white: CreateGameResponse,
    val black: JoinGameResponse,
) {
    val id: Long = white.gameId
}
