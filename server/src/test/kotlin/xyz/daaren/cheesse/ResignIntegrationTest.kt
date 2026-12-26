package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class ResignIntegrationTest : ServerIntegrationTest() {
    private val blackWins = GameOutcome(PlayerColor.BLACK, GameEndReason.RESIGNATION)

    @Test
    fun `resigning on the own turn ends the game for both players`() {
        val game = api.startGame()
        val players = connectPlayers(game)

        players.white.send(ClientMessage.Resign)

        players.forEach { assertEquals(blackWins, it.expect<ServerMessage.GameEnded>().outcome) }
        assertEquals(GameStatus.FINISHED, api.getGame(game.id).status)
        assertEquals(blackWins, api.getGame(game.id).outcome)
    }

    @Test
    fun `resigning on the turn of the opponent is allowed`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4") }

        players.white.send(ClientMessage.Resign)

        players.forEach { assertEquals(blackWins, it.expect<ServerMessage.GameEnded>().outcome) }
    }

    @Test
    fun `resigning before an opponent joined is rejected`() {
        val lobby = api.createGame()
        val host = connect(lobby.gameId, lobby.playerToken).also { it.expect<ServerMessage.Snapshot>() }

        host.send(ClientMessage.Resign)

        assertContains(host.expect<ServerMessage.Error>().message, "opponent")
        assertEquals(GameStatus.WAITING, api.getGame(lobby.gameId).status)
    }

    @Test
    fun `resigning a finished game is rejected and keeps the result`() {
        val game = api.startGame()
        val players = connectPlayers(game).also { it.play("f2f3", "e7e5", "g2g4", "d8h4") }
        players.forEach { it.expect<ServerMessage.GameEnded>() }

        players.black.send(ClientMessage.Resign)

        assertContains(players.black.expect<ServerMessage.Error>().message, "Game is over")
        players.white.expectNothing()
        assertEquals(GameEndReason.CHECKMATE, api.getGame(game.id).outcome?.reason)
    }

    @Test
    fun `moves after a resignation are rejected`() {
        val players = connectPlayers(api.startGame())
        players.black.send(ClientMessage.Resign)
        players.forEach { it.expect<ServerMessage.GameEnded>() }

        players.white.sendMove("e2e4")

        assertContains(players.white.expect<ServerMessage.Error>().message, "Game is over")
        players.black.expectNothing()
    }
}
