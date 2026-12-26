package xyz.daaren.cheesse.api

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** Deployed clients and servers rely on these exact messages, so changing an expected string breaks them. */
class MessageFormatTest {
    @Test
    fun `client move keeps its format`() {
        assertFormat("""{"type":"xyz.daaren.cheesse.api.ClientMessage.Move","moveUci":"e2e4"}""", ClientMessage.Move("e2e4"))
    }

    @Test
    fun `resign keeps its format`() {
        assertFormat("""{"type":"xyz.daaren.cheesse.api.ClientMessage.Resign"}""", ClientMessage.Resign)
    }

    @Test
    fun `takeback requests and answers keep their format`() {
        assertFormat("""{"type":"xyz.daaren.cheesse.api.ClientMessage.RequestTakeback"}""", ClientMessage.RequestTakeback)
        assertFormat(
            """{"type":"xyz.daaren.cheesse.api.ClientMessage.RespondTakeback","accept":true}""",
            ClientMessage.RespondTakeback(accept = true),
        )
    }

    @Test
    fun `takeback announcements keep their format`() {
        assertFormat(
            """{"type":"xyz.daaren.cheesse.api.ServerMessage.TakebackRequested","by":"BLACK"}""",
            ServerMessage.TakebackRequested(PlayerColor.BLACK),
        )
        assertFormat(
            """{"type":"xyz.daaren.cheesse.api.ServerMessage.TakebackResolved","accepted":false}""",
            ServerMessage.TakebackResolved(accepted = false),
        )
    }

    @Test
    fun `server move keeps its format`() {
        assertFormat(
            """{"type":"xyz.daaren.cheesse.api.ServerMessage.Move","fen":"fen","startFen":"start","movesUci":["e2e4"]}""",
            ServerMessage.Move("fen", "start", listOf("e2e4")),
        )
    }

    @Test
    fun `a move in a timed game carries the clock`() {
        assertFormat(
            """{"type":"xyz.daaren.cheesse.api.ServerMessage.Move","fen":"fen",""" +
                """"clock":{"whiteMs":1000,"blackMs":2000,"running":"BLACK"}}""",
            ServerMessage.Move("fen", clock = ClockState(whiteMs = 1000, blackMs = 2000, running = PlayerColor.BLACK)),
        )
    }

    @Test
    fun `server error keeps its format`() {
        assertFormat("""{"type":"xyz.daaren.cheesse.api.ServerMessage.Error","message":"no"}""", ServerMessage.Error("no"))
    }

    @Test
    fun `game start keeps its format`() {
        assertFormat("""{"type":"xyz.daaren.cheesse.api.ServerMessage.GameStart"}""", ServerMessage.GameStart)
    }

    @Test
    fun `player presence keeps its format`() {
        assertFormat(
            """{"type":"xyz.daaren.cheesse.api.ServerMessage.PlayerPresence","color":"WHITE","connected":false,"forfeitInMs":60000}""",
            ServerMessage.PlayerPresence(PlayerColor.WHITE, connected = false, forfeitInMs = 60_000),
        )
    }

    private fun assertFormat(
        expected: String,
        message: ClientMessage,
    ) = assertEquals(expected, Json.encodeToString<ClientMessage>(message))

    private fun assertFormat(
        expected: String,
        message: ServerMessage,
    ) = assertEquals(expected, Json.encodeToString<ServerMessage>(message))
}
