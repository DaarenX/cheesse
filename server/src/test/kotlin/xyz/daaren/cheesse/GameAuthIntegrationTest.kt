package xyz.daaren.cheesse

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.JoinGameRequest
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GameAuthIntegrationTest : ServerIntegrationTest() {
    @Test
    fun `anonymous users can create a game and join exactly once`() {
        val createResponse = api.createGame()

        assertTrue(createResponse.joinToken.isNotBlank())
        assertTrue(createResponse.playerToken.isNotBlank())
        assertEquals(PlayerColor.WHITE, createResponse.color)

        val joinResponse = api.joinGame(createResponse.joinToken)

        assertEquals(createResponse.gameId, joinResponse.gameId)
        assertNotEquals(createResponse.playerId, joinResponse.playerId)
        assertTrue(joinResponse.playerToken.isNotBlank())
        assertEquals(PlayerColor.BLACK, joinResponse.color)

        api.post("/games/join", JoinGameRequest(createResponse.joinToken)).expectStatus().isEqualTo(409)
    }

    @Test
    fun `creator can choose black and joiner becomes white`() {
        val createResponse = api.createGame(GameColorPreference.BLACK)

        assertEquals(PlayerColor.BLACK, createResponse.color)

        val joinResponse = api.joinGame(createResponse.joinToken)

        assertEquals(PlayerColor.WHITE, joinResponse.color)
        assertNotEquals(createResponse.playerId, joinResponse.playerId)
    }

    @Test
    fun `creator can request random color`() {
        val createResponse = api.createGame(GameColorPreference.RANDOM)

        assertTrue(createResponse.color == PlayerColor.WHITE || createResponse.color == PlayerColor.BLACK)

        val joinResponse = api.joinGame(createResponse.joinToken)
        val expectedJoinerColor = if (createResponse.color == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE
        assertEquals(expectedJoinerColor, joinResponse.color)
    }

    @Test
    fun `preflight request from web client origin is accepted`() {
        api.client
            .options()
            .uri("/games")
            .header(HttpHeaders.ORIGIN, "http://localhost:3000")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type")
            .exchange()
            .expectStatus()
            .isOk
            .expectHeader()
            .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "*")
            .expectHeader()
            .value(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS) { headerValue ->
                assertNotNull(headerValue)
                assertTrue(headerValue.contains(HttpMethod.POST.name()))
            }
    }

    @Test
    fun `websocket accepts authenticated players only and does not leak auth tokens`() {
        val game = api.startGame()
        assertEquals(1008, connect(game.id, "invalid-token").awaitCloseCode())

        val white = connect(game.id, game.white.playerToken)
        white.sendMove("e2e4")
        val moveMessage = white.nextText()

        assertTrue(moveMessage.contains("\"movesUci\":[\"e2e4\"]"), moveMessage)
        listOf("joinToken", "playerToken", game.white.playerToken, game.black.playerToken).forEach {
            assertFalse(moveMessage.contains(it), moveMessage)
        }
    }

    @Test
    fun `websocket broadcasts game start when both players are connected`() {
        val created = api.createGame()
        val creatorSocket = connect(created.gameId, created.playerToken)
        val joined = api.joinGame(created.joinToken)
        val joinerSocket = connect(created.gameId, joined.playerToken)

        creatorSocket.expect<ServerMessage.GameStart>()
        joinerSocket.expect<ServerMessage.GameStart>()
    }
}
