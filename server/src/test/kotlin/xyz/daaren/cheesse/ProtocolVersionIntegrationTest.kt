package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import kotlin.test.Test
import kotlin.test.assertEquals

class ProtocolVersionIntegrationTest : ServerIntegrationTest() {
    private val foolsMate = arrayOf("f2f3", "e7e5", "g2g4", "d8h4")

    @Test
    fun `a returning version 2 client receives the current game first`() {
        val game = api.startGame()
        connectPlayers(game).play("e2e4", "e7e5")

        val snapshot = connect(game.id, game.white.playerToken).expect<ServerMessage.Snapshot>()

        assertEquals(DEFAULT_FEN, snapshot.startFen)
        assertEquals(listOf("e2e4", "e7e5"), snapshot.movesUci)
        assertEquals(null, snapshot.outcome)
    }

    @Test
    fun `the snapshot of a finished game contains its outcome`() {
        val game = api.startGame()
        connectPlayers(game).play(*foolsMate)

        val snapshot = connect(game.id, game.black.playerToken).expect<ServerMessage.Snapshot>()

        assertEquals(GameOutcome(PlayerColor.BLACK, GameEndReason.CHECKMATE), snapshot.outcome)
    }

    @Test
    fun `a returning version 1 client receives the history as a move`() {
        val game = api.startGame()
        connectPlayers(game).play("e2e4", "e7e5")

        val move = connect(game.id, game.white.playerToken, protocolVersion = null).expect<ServerMessage.Move>()

        assertEquals(DEFAULT_FEN, move.startFen)
        assertEquals(listOf("e2e4", "e7e5"), move.movesUci)
    }

    @Test
    fun `version 1 clients never receive new message types`() {
        val game = api.startGame()
        val players = connectPlayers(game, protocolVersion = null)

        players.play(*foolsMate)

        players.forEach { it.expectNothing() }
    }

    @Test
    fun `a version 1 client in a new game only receives game start`() {
        val game = api.startGame()
        val white = connect(game.id, game.white.playerToken, protocolVersion = null)
        connect(game.id, game.black.playerToken)

        white.expect<ServerMessage.GameStart>()
        white.expectNothing()
    }

    @Test
    fun `an unreadable protocol version is treated as version 1`() {
        val game = api.createGame()

        connect("${game.gameId}?playerToken=${game.playerToken}&protocolVersion=new").expectNothing()
    }
}
