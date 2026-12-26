package xyz.daaren.cheesse

import kotlin.test.Test
import kotlin.test.assertEquals

private const val BAD_DATA = 1007
private const val POLICY_VIOLATION = 1008

class WebSocketCloseIntegrationTest : ServerIntegrationTest() {
    @Test
    fun `a malformed payload closes with 1007`() {
        listOf("not json", "{}", """{"type":"unknown"}""").forEach { payload ->
            val game = api.createGame()
            val socket = connect(game.gameId, game.playerToken)

            socket.sendText(payload)

            assertEquals(BAD_DATA, socket.awaitCloseCode(), payload)
        }
    }

    @Test
    fun `a missing player token closes with 1008`() {
        val game = api.createGame()

        assertEquals(POLICY_VIOLATION, connect("${game.gameId}").awaitCloseCode())
        assertEquals(POLICY_VIOLATION, connect(game.gameId, "").awaitCloseCode())
    }

    @Test
    fun `a player token from another game closes with 1008`() {
        val game = api.createGame()
        val otherGame = api.createGame()

        assertEquals(POLICY_VIOLATION, connect(game.gameId, otherGame.playerToken).awaitCloseCode())
    }

    @Test
    fun `a game id that is not a number closes with 1007`() {
        val game = api.createGame()

        assertEquals(BAD_DATA, connect("abc?playerToken=${game.playerToken}").awaitCloseCode())
    }
}
