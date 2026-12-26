package xyz.daaren.cheesse

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.persistence.game.GameEntity
import xyz.daaren.cheesse.persistence.game.GameRepository
import xyz.daaren.cheesse.websocket.game.GameCleanupJob
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@ExtendWith(OutputCaptureExtension::class)
class GameCleanupIntegrationTest : ServerIntegrationTest() {
    @Autowired
    private lateinit var gameRepository: GameRepository

    @Autowired
    private lateinit var cleanup: GameCleanupJob

    private val old = Instant.now().minus(Duration.ofHours(25))
    private val recent = Instant.now().minus(Duration.ofHours(23))

    @Test
    fun `only lobbies that are too old are deleted`() {
        val oldLobby = save(GameStatus.WAITING, createdAt = old)
        val recentLobby = save(GameStatus.WAITING, createdAt = recent)

        clean()

        assertNull(find(oldLobby))
        assertNotNull(find(recentLobby))
    }

    @Test
    fun `only active games without a recent update are deleted`() {
        val abandoned = save(GameStatus.ACTIVE, createdAt = old)
        val played = save(GameStatus.ACTIVE, createdAt = old, updatedAt = recent)

        clean()

        assertNull(find(abandoned))
        assertNotNull(find(played))
    }

    @Test
    fun `finished games are kept`() {
        val finished = save(GameStatus.FINISHED, createdAt = old)

        clean()

        assertNotNull(find(finished))
    }

    @Test
    fun `games with a connected player are kept until the player leaves`() {
        val lobby = api.createGame()
        val host = connect(lobby.gameId, lobby.playerToken).also { it.expect<ServerMessage.Snapshot>() }
        makeOld(lobby.gameId)

        clean()
        assertNotNull(find(lobby.gameId))

        host.close()
        host.awaitCloseCode()
        assertDeletedSoon(lobby.gameId)
    }

    @Test
    fun `a legacy game that is over on the board is finished instead`() {
        val checkmate = save(GameStatus.ACTIVE, createdAt = old, moves = "f2f3 e7e5 g2g4 d8h4")

        clean()

        val game = api.getGame(checkmate)
        assertEquals(GameStatus.FINISHED, game.status)
        assertEquals(GameOutcome(PlayerColor.BLACK, GameEndReason.CHECKMATE), game.outcome)
    }

    @Test
    fun `a join between the check and the deletion wins`() {
        val lobby = save(GameStatus.ACTIVE, createdAt = old, updatedAt = Instant.now())

        val deleted = runBlocking { gameRepository.deleteLobby(lobby, createdBefore = recent) }

        assertEquals(0, deleted)
        assertNotNull(find(lobby))
    }

    @Test
    fun `the number of deleted games is logged unless it is zero`(output: CapturedOutput) {
        clean()
        val before = output.out.length
        clean()
        assertFalse("Deleted" in output.out.substring(before))

        repeat(2) { save(GameStatus.WAITING, createdAt = old) }
        clean()

        assertContains(output.out.substring(before), "Deleted 2 abandoned games")
    }

    private fun clean() = runBlocking { cleanup.deleteAbandonedGames() }

    private fun find(id: Long): GameEntity? = runBlocking { gameRepository.findById(id) }

    private fun save(
        status: GameStatus,
        createdAt: Instant,
        updatedAt: Instant = createdAt,
        moves: String = "",
    ): Long =
        runBlocking {
            val game = GameEntity(joinToken = UUID.randomUUID(), status = status, createdAt = createdAt, updatedAt = updatedAt)
            gameRepository.save(game.copy(moveHistory = moves)).id!!
        }

    private fun makeOld(id: Long) = runBlocking { gameRepository.save(find(id)!!.copy(createdAt = old, updatedAt = old)) }

    /** The server notices the end of a connection a moment after the client. */
    private fun assertDeletedSoon(id: Long) {
        repeat(20) {
            clean()
            if (find(id) == null) return
            Thread.sleep(50)
        }
        assertNull(find(id))
    }
}
