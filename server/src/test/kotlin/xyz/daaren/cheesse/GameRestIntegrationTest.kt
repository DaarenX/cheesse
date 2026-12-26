package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.JoinGameRequest
import xyz.daaren.cheesse.api.ServerMessage
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameRestIntegrationTest : ServerIntegrationTest() {
    @Test
    fun `game can be read by id after a move`() {
        val game = api.startGame()
        val white = connect(game.id, game.white.playerToken)
        white.sendMove("e2e4")
        white.await<ServerMessage.Move>()

        val response = api.getGame(game.id)

        assertEquals(game.id, response.id)
        assertTrue(response.fen.startsWith("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b"), response.fen)
        assertEquals("e4", response.pgn)
        assertEquals(game.white.playerId, response.whitePlayerId)
        assertEquals(game.black.playerId, response.blackPlayerId)
    }

    @Test
    fun `reading an unknown game returns 404`() {
        api.client
            .get()
            .uri("/games/${Long.MAX_VALUE}")
            .exchange()
            .expectStatus()
            .isNotFound
    }

    @Test
    fun `joining with an unknown token returns 404`() {
        api.post("/games/join", JoinGameRequest(UUID.randomUUID().toString())).expectStatus().isNotFound
    }

    @Test
    fun `joining with a token that is not a UUID returns 404`() {
        api.post("/games/join", JoinGameRequest("not-a-uuid")).expectStatus().isNotFound
    }

    @Test
    fun `creating a game with an unknown color returns 400`() {
        api.post("/games", """{"color":"GREEN"}""").expectStatus().isBadRequest
    }

    @Test
    fun `only one of two concurrent joins gets the seat`() {
        repeat(5) {
            val joinToken = api.createGame().joinToken

            val statuses = joinTwiceAtOnce(joinToken)

            assertEquals(listOf(200, 409), statuses.sorted())
        }
    }

    private fun joinTwiceAtOnce(joinToken: String): List<Int> =
        Executors.newFixedThreadPool(2).use { executor ->
            val join = Callable { joinStatus(joinToken) }
            executor.invokeAll(listOf(join, join)).map { it.get() }
        }

    private fun joinStatus(joinToken: String): Int =
        api
            .post("/games/join", JoinGameRequest(joinToken))
            .returnResult(String::class.java)
            .status
            .value()
}
