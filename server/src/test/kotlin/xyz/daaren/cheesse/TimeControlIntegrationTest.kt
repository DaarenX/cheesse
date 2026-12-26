package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.CreateGameRequest
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.api.TimeControl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimeControlIntegrationTest : ServerIntegrationTest() {
    private val threePlusTwo = TimeControl(initialMs = 180_000, incrementMs = 2_000)

    @Test
    fun `both players learn the time control`() {
        val created = api.createGame(timeControl = threePlusTwo)
        assertEquals(threePlusTwo, created.timeControl)
        assertEquals(threePlusTwo, api.joinGame(created.joinToken).timeControl)

        val snapshot = connect(created.gameId, created.playerToken).expect<ServerMessage.Snapshot>()

        assertEquals(threePlusTwo, snapshot.timeControl)
        assertEquals(ClockState(180_000, 180_000, running = null), snapshot.clock)
    }

    @Test
    fun `invalid time controls are rejected with 400`() {
        listOf(TimeControl(59_999, 0), TimeControl(10_800_001, 0), TimeControl(60_000, 60_001)).forEach {
            api.post("/games", CreateGameRequest(GameColorPreference.WHITE, it)).expectStatus().isBadRequest
        }
    }

    @Test
    fun `a request without a time control creates an unlimited game`() {
        api.post("/games", """{"color":"WHITE"}""").expectStatus().isCreated
        val game = api.startGame()
        assertNull(game.white.timeControl)
        assertNull(game.black.timeControl)
        val players = connectPlayers(game)

        players.white.sendMove("e2e4")

        assertNull(players.black.expect<ServerMessage.Move>().clock)
        val snapshot = connect(game.id, game.white.playerToken).expect<ServerMessage.Snapshot>()
        assertNull(snapshot.timeControl)
        assertNull(snapshot.clock)
    }
}
