package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertEquals

class HeartbeatIntegrationTest : ShortTimeoutsIntegrationTest() {
    @Test
    fun `a connection that shows no sign of life counts as disconnected`() {
        val game = api.startGame()
        val white = connect(game.id, game.white.playerToken)
        connectWithoutReading(game.id, game.black.playerToken)
        white.await<ServerMessage.GameStart>()

        val presence = white.expect<ServerMessage.PlayerPresence>()

        assertEquals(ServerMessage.PlayerPresence(PlayerColor.BLACK, connected = false, forfeitInMs = GRACE_MS), presence)
    }

    @Test
    fun `answering pings keeps a silent player connected`() {
        val game = api.startGame()

        val players = connectPlayers(game)

        players.white.expectNothing(millis = 2000)
        players.play("e2e4")
    }
}
