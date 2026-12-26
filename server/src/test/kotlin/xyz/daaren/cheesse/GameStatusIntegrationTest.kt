package xyz.daaren.cheesse

import kotlinx.coroutines.runBlocking
import org.springframework.beans.factory.annotation.Autowired
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.persistence.game.GameEntity
import xyz.daaren.cheesse.persistence.game.GameRepository
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameStatusIntegrationTest : ServerIntegrationTest() {
    @Autowired
    private lateinit var gameRepository: GameRepository

    @Test
    fun `a game waits until an opponent joins`() {
        val created = api.createGame()
        assertEquals(GameStatus.WAITING, api.getGame(created.gameId).status)

        api.joinGame(created.joinToken)

        val joined = api.getGame(created.gameId)
        assertEquals(GameStatus.ACTIVE, joined.status)
        assertNull(joined.outcome)
    }

    @Test
    fun `a move in a waiting game is rejected and changes nothing`() {
        val created = api.createGame()
        val host = connect(created.gameId, created.playerToken)

        host.sendMove("e2e4")

        assertContains(host.await<ServerMessage.Error>().message, "opponent")
        assertEquals(DEFAULT_FEN, api.getGame(created.gameId).fen)
    }

    @Test
    fun `an ordinary move keeps the game active and updates its timestamp`() {
        val game = api.startGame()
        val before = entity(game.id)

        connectPlayers(game).play("e2e4")

        val after = entity(game.id)
        assertEquals(GameStatus.ACTIVE, after.status)
        assertEquals(before.createdAt, after.createdAt)
        assertTrue(after.updatedAt > before.updatedAt)
    }

    @Test
    fun `checkmate finishes the game with a winner`() {
        val game = api.startGame()

        connectPlayers(game).play("f2f3", "e7e5", "g2g4", "d8h4")

        assertFinished(game.id, GameOutcome(PlayerColor.BLACK, GameEndReason.CHECKMATE))
    }

    @Test
    fun `threefold repetition finishes the game without a winner`() {
        val game = api.startGame()

        connectPlayers(game).play("g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1", "f6g8")

        assertFinished(game.id, GameOutcome(null, GameEndReason.THREEFOLD_REPETITION))
    }

    @Test
    fun `a move finishes a legacy game that was already over`() {
        val legacy = runBlocking { gameRepository.save(legacyCheckmate()) }
        val white = connect(legacy.id!!, legacy.whitePlayerToken.toString())

        white.sendMove("e2e4")

        assertContains(white.await<ServerMessage.Error>().message, "Game is over")
        assertFinished(legacy.id!!, GameOutcome(PlayerColor.BLACK, GameEndReason.CHECKMATE))
    }

    private fun assertFinished(
        id: Long,
        outcome: GameOutcome,
    ) {
        val game = api.getGame(id)
        assertEquals(GameStatus.FINISHED, game.status)
        assertEquals(outcome, game.outcome)
    }

    private fun entity(id: Long): GameEntity = runBlocking { gameRepository.findById(id)!! }

    /** Written before games had a status: over on the board, but migrated as active. */
    private fun legacyCheckmate() =
        GameEntity(
            fen = "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3",
            moveHistory = "f2f3 e7e5 g2g4 d8h4",
            joinToken = UUID.randomUUID(),
            whitePlayerId = 1,
            whitePlayerToken = UUID.randomUUID(),
            blackPlayerId = 2,
            blackPlayerToken = UUID.randomUUID(),
            status = GameStatus.ACTIVE,
        )
}
