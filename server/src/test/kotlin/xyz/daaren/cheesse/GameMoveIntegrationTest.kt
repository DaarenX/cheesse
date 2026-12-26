package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class GameMoveIntegrationTest : ServerIntegrationTest() {
    @Test
    fun `a legal move is broadcast to both players`() {
        val players = connectPlayers(api.startGame())

        players.white.sendMove("e2e4")

        val expected =
            ServerMessage.Move(
                fen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
                startFen = DEFAULT_FEN,
                movesUci = listOf("e2e4"),
            )
        players.forEach { assertEquals(expected, it.expect<ServerMessage.Move>()) }
    }

    @Test
    fun `an illegal move is reported to the sender only and keeps the connection usable`() {
        val players = connectPlayers(api.startGame())

        players.white.sendMove("e2e5")

        assertContains(players.white.expect<ServerMessage.Error>().message, "Illegal move: e2e5")
        players.play("e2e4", "e7e5")
    }

    @Test
    fun `a move out of turn is reported to the sender only and keeps the connection usable`() {
        val players = connectPlayers(api.startGame())

        players.black.sendMove("e7e5")

        assertContains(players.black.expect<ServerMessage.Error>().message, "It is not your turn")
        players.play("e2e4", "e7e5")
    }

    @Test
    fun `checkmate is announced after the final move and ends the game`() {
        val players = connectPlayers(api.startGame())
        players.play("f2f3", "e7e5", "g2g4", "d8h4")

        val outcome = GameOutcome(PlayerColor.BLACK, GameEndReason.CHECKMATE)
        players.forEach { assertEquals(outcome, it.expect<ServerMessage.GameEnded>().outcome) }

        players.white.sendMove("e2e4")
        assertContains(players.white.expect<ServerMessage.Error>().message, "Game is over")
        players.black.expectNothing()
    }
}
