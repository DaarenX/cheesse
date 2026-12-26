package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class TakebackIntegrationTest : ServerIntegrationTest() {
    private val accept = ClientMessage.RespondTakeback(accept = true)
    private val decline = ClientMessage.RespondTakeback(accept = false)

    @Test
    fun `an unanswered move is taken back alone`() {
        val game = api.startGame()
        val players = connectPlayers(game).also { it.play("e2e4", "e7e5", "g1f3") }

        players.white.requestTakeback(players, PlayerColor.WHITE)
        players.black.send(accept)

        players.assertTakenBack("e2e4", "e7e5")
        assertEquals("e4 e5", api.getGame(game.id).pgn)
        players.white.sendMove("f1c4")
        players.forEach { assertEquals(listOf("e2e4", "e7e5", "f1c4"), it.expect<ServerMessage.Move>().movesUci) }
    }

    @Test
    fun `an answered move is taken back with the answer`() {
        val game = api.startGame()
        val players = connectPlayers(game).also { it.play("e2e4", "e7e5", "g1f3") }

        players.black.requestTakeback(players, PlayerColor.BLACK)
        players.white.send(accept)

        players.assertTakenBack("e2e4")
        assertContains(api.getGame(game.id).fen, " b ")
    }

    @Test
    fun `declining changes nothing and allows another request`() {
        val game = api.startGame()
        val players = connectPlayers(game).also { it.play("e2e4") }

        players.white.requestTakeback(players, PlayerColor.WHITE)
        players.black.send(decline)

        players.assertResolved(accepted = false)
        assertEquals("e4", api.getGame(game.id).pgn)
        players.white.requestTakeback(players, PlayerColor.WHITE)
    }

    @Test
    fun `a new move cancels the request`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4") }
        players.white.requestTakeback(players, PlayerColor.WHITE)

        players.black.sendMove("e7e5")

        players.assertResolved(accepted = false)
        players.forEach { assertEquals(2, it.expect<ServerMessage.Move>().movesUci.size) }
        players.black.send(accept)
        assertContains(players.black.expect<ServerMessage.Error>().message, "no takeback request")
    }

    @Test
    fun `a rejected move does not cancel the request`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4") }
        players.white.requestTakeback(players, PlayerColor.WHITE)

        players.black.sendMove("e7e2")
        players.black.expect<ServerMessage.Error>()
        players.black.send(accept)

        players.assertTakenBack()
    }

    @Test
    fun `the end of the game cancels the request`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4") }
        players.white.requestTakeback(players, PlayerColor.WHITE)

        players.black.send(ClientMessage.Resign)

        players.assertResolved(accepted = false)
        players.forEach { it.expect<ServerMessage.GameEnded>() }
    }

    @Test
    fun `a disconnect of either player cancels the request`() {
        listOf(ConnectedPlayers::white, ConnectedPlayers::black).forEach { leaving ->
            val players = connectPlayers(api.startGame()).also { it.play("e2e4") }
            players.white.requestTakeback(players, PlayerColor.WHITE)

            leaving(players).close()

            val remaining = if (leaving(players) == players.white) players.black else players.white
            assertEquals(false, remaining.await<ServerMessage.TakebackResolved>().accepted)
        }
    }

    @Test
    fun `a returning player learns about the open request`() {
        val game = api.startGame()
        val players = connectPlayers(game).also { it.play("e2e4") }
        players.white.requestTakeback(players, PlayerColor.WHITE)

        val secondTab = connect(game.id, game.black.playerToken)

        assertEquals(PlayerColor.WHITE, secondTab.await<ServerMessage.TakebackRequested>().by)
    }

    @Test
    fun `players need a move to take back`() {
        val players = connectPlayers(api.startGame())
        players.white.assertRequestRejected("no move")
        players.play("e2e4")

        players.black.assertRequestRejected("no move")
    }

    @Test
    fun `finished games cannot be changed`() {
        val players = connectPlayers(api.startGame()).also { it.play("f2f3", "e7e5", "g2g4", "d8h4") }
        players.forEach { it.expect<ServerMessage.GameEnded>() }

        players.white.assertRequestRejected("Game is over")
    }

    @Test
    fun `only one request can be open and only the opponent can answer it`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4", "e7e5") }
        players.white.requestTakeback(players, PlayerColor.WHITE)

        players.white.assertRequestRejected("already")
        players.black.assertRequestRejected("already")
        players.white.send(accept)
        assertContains(players.white.expect<ServerMessage.Error>().message, "own")
        players.black.expectNothing()
    }

    @Test
    fun `an answer without a request is rejected`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4") }

        players.black.send(accept)

        assertContains(players.black.expect<ServerMessage.Error>().message, "no takeback request")
    }

    @Test
    fun `a request fails if the app of the opponent is too old`() {
        val game = api.startGame()
        val white = connect(game.id, game.white.playerToken)
        val black = connect(game.id, game.black.playerToken, protocolVersion = null)
        white.await<ServerMessage.GameStart>()
        white.sendMove("e2e4")
        white.expect<ServerMessage.Move>()

        white.assertRequestRejected("not support")

        black.await<ServerMessage.Move>()
        black.expectNothing()
    }

    @Test
    fun `a request fails while the opponent is away`() {
        val players = connectPlayers(api.startGame()).also { it.play("e2e4") }
        players.black.close()
        players.white.expect<ServerMessage.PlayerPresence>()

        players.white.assertRequestRejected("not connected")
    }

    private fun TestSocket.requestTakeback(
        players: ConnectedPlayers,
        color: PlayerColor,
    ) {
        send(ClientMessage.RequestTakeback)
        players.forEach { assertEquals(color, it.expect<ServerMessage.TakebackRequested>().by) }
    }

    private fun TestSocket.assertRequestRejected(reason: String) {
        send(ClientMessage.RequestTakeback)
        assertContains(expect<ServerMessage.Error>().message, reason)
    }

    private fun ConnectedPlayers.assertResolved(accepted: Boolean) =
        forEach { assertEquals(accepted, it.expect<ServerMessage.TakebackResolved>().accepted) }

    private fun ConnectedPlayers.assertTakenBack(vararg remaining: String) {
        assertResolved(accepted = true)
        forEach { assertEquals(remaining.toList(), it.expect<ServerMessage.Move>().movesUci) }
    }
}
