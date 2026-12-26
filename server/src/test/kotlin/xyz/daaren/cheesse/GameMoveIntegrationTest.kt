package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

class GameMoveIntegrationTest : ServerIntegrationTest() {
    private lateinit var white: TestSocket
    private lateinit var black: TestSocket

    @Test
    fun `a legal move is broadcast to both players`() {
        connectPlayers()

        white.sendMove("e2e4")

        val expected =
            ServerMessage.Move(
                fen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
                startFen = DEFAULT_FEN,
                movesUci = listOf("e2e4"),
            )
        assertEquals(expected, white.nextReply())
        assertEquals(expected, black.nextReply())
    }

    @Test
    fun `an illegal move is reported to the sender only and keeps the connection usable`() {
        connectPlayers()

        white.sendMove("e2e5")

        assertContains(assertIs<ServerMessage.Error>(white.nextReply()).message, "Illegal move: e2e5")
        assertStillPlayable()
    }

    @Test
    fun `a move out of turn is reported to the sender only and keeps the connection usable`() {
        connectPlayers()

        black.sendMove("e7e5")

        assertContains(assertIs<ServerMessage.Error>(black.nextReply()).message, "It is not your turn")
        assertStillPlayable()
    }

    @Test
    fun `moves after checkmate are answered with an error`() {
        connectPlayers()
        play("f2f3", "e7e5", "g2g4", "d8h4")

        white.sendMove("e2e4")

        assertContains(assertIs<ServerMessage.Error>(white.nextReply()).message, "Game is over")
        black.expectNothing()
    }

    private fun connectPlayers() {
        val game = api.startGame()
        white = connect(game.id, game.white.playerToken)
        black = connect(game.id, game.black.playerToken)
        white.await<ServerMessage.GameStart>()
        black.await<ServerMessage.GameStart>()
    }

    /** GameStart is sent twice when both players connect at the same moment, see issue 03. */
    private fun TestSocket.nextReply(): ServerMessage = generateSequence { next() }.first { it != ServerMessage.GameStart }

    /** The next message of both players is this move, so neither received anything in between. */
    private fun assertStillPlayable() = play("e2e4", "e7e5")

    private fun play(vararg moves: String) {
        moves.forEachIndexed { index, move ->
            (if (index % 2 == 0) white else black).sendMove(move)
            listOf(white, black).forEach { assertEquals(move, assertIs<ServerMessage.Move>(it.nextReply()).movesUci.last()) }
        }
    }
}
