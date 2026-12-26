package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DisconnectIntegrationTest : ShortTimeoutsIntegrationTest() {
    private val blackIsGone = ServerMessage.PlayerPresence(PlayerColor.BLACK, connected = false, forfeitInMs = GRACE_MS)
    private val blackIsBack = ServerMessage.PlayerPresence(PlayerColor.BLACK, connected = true)

    @Test
    fun `a player who does not return in time loses`() {
        val game = api.startGame()
        val (white, black) = connectPlayers(game)

        black.close()

        assertEquals(blackIsGone, white.next())
        val outcome = GameOutcome(PlayerColor.WHITE, GameEndReason.ABANDONMENT)
        assertEquals(ServerMessage.GameEnded(outcome), white.next())
        assertEquals(GameStatus.FINISHED, api.getGame(game.id).status)
        assertEquals(outcome, api.getGame(game.id).outcome)
    }

    @Test
    fun `a player who returns in time keeps playing`() {
        val game = api.startGame()
        val (white, black) = connectPlayers(game)
        black.close()
        assertEquals(blackIsGone, white.next())

        val returned = connect(game.id, game.black.playerToken)

        assertEquals(blackIsBack, white.next())
        white.expect<ServerMessage.GameStart>()
        white.expectNothing(GRACE_MS + 300)
        returned.await<ServerMessage.GameStart>()
        ConnectedPlayers(white, returned).play("e2e4")
    }

    @Test
    fun `nobody wins when both players are gone`() {
        val game = api.startGame()
        connectPlayers(game).forEach { it.close() }

        Thread.sleep(GRACE_MS + 500)

        assertEquals(GameStatus.ACTIVE, api.getGame(game.id).status)
        val white = connect(game.id, game.white.playerToken)
        assertEquals(false, white.expect<ServerMessage.Snapshot>().opponentConnected)
        connect(game.id, game.black.playerToken)
        assertEquals(blackIsBack, white.next())
    }

    @Test
    fun `closing one of two tabs is not a disconnect`() {
        val game = api.startGame()
        val (white, black) = connectPlayers(game)
        connect(game.id, game.black.playerToken).await<ServerMessage.GameStart>()
        white.expect<ServerMessage.GameStart>()

        black.close()

        white.expectNothing()
    }

    @Test
    fun `a checkmate before the grace period ends stands`() {
        val game = api.startGame()
        val (white, black) = connectPlayers(game).also { it.play("f2f3", "e7e5", "g2g4") }
        white.close()
        black.expect<ServerMessage.PlayerPresence>()

        black.sendMove("d8h4")

        black.expect<ServerMessage.Move>()
        assertEquals(GameEndReason.CHECKMATE, black.expect<ServerMessage.GameEnded>().outcome.reason)
        black.expectNothing(GRACE_MS + 300)
        assertEquals(GameEndReason.CHECKMATE, api.getGame(game.id).outcome?.reason)
    }

    @Test
    fun `the snapshot tells whether the opponent is there`() {
        val game = api.startGame()
        val (white, black) = connectPlayers(game)
        val whileConnected = connect(game.id, game.white.playerToken).expect<ServerMessage.Snapshot>()
        assertEquals(true, whileConnected.opponentConnected)
        assertEquals(null, whileConnected.opponentForfeitInMs)
        black.close()
        white.await<ServerMessage.PlayerPresence>()

        val whileGone = connect(game.id, game.white.playerToken).expect<ServerMessage.Snapshot>()

        assertEquals(false, whileGone.opponentConnected)
        assertTrue(whileGone.opponentForfeitInMs!! in 1..GRACE_MS)
    }

    @Test
    fun `leaving a lobby or a finished game is not announced`() {
        val lobby = api.createGame()
        val tab = connect(lobby.gameId, lobby.playerToken).also { it.expect<ServerMessage.Snapshot>() }
        connect(lobby.gameId, lobby.playerToken).also { it.expect<ServerMessage.Snapshot>() }.close()
        tab.expectNothing()

        val game = api.startGame()
        val (white, black) = connectPlayers(game).also { it.play("f2f3", "e7e5", "g2g4", "d8h4") }
        white.expect<ServerMessage.GameEnded>()
        black.close()
        white.expectNothing()
    }
}
