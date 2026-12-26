package xyz.daaren.cheesse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.OptimisticLockingFailureException
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.domain.game.AuthenticatedParticipant
import xyz.daaren.cheesse.domain.game.GameChange
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.domain.game.GameService
import xyz.daaren.cheesse.domain.game.GameStore
import xyz.daaren.cheesse.domain.game.MoveExecutionResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class GameConcurrencyIntegrationTest : ServerIntegrationTest() {
    @Autowired
    private lateinit var gameService: GameService

    @Autowired
    private lateinit var gamePlayService: GamePlayService

    @Autowired
    private lateinit var gameStore: GameStore

    @Test
    fun `a join that lands during another write is not lost`() =
        runBlocking {
            val created = gameService.createGame()
            var attempts = 0

            gameStore.update(created.gameId) { game ->
                if (attempts++ == 0) runBlocking { gameService.joinGame(created.joinToken.toString()) }
                GameChange(Unit, game.copy(pgn = "changed"))
            }

            val game = gameService.getGame(created.gameId)
            assertEquals(2, attempts)
            assertEquals("changed", game.pgn)
            assertNotNull(game.blackSeat)
            assertEquals(GameStatus.ACTIVE, game.status)
        }

    @Test
    fun `only one of two concurrent moves is played`() =
        runBlocking {
            repeat(20) {
                val (gameId, white) = startGame()

                val results = moveAtOnce(white, listOf("e2e4", "d2d4"))

                val played = results.filterIsInstance<MoveExecutionResult.Success>().single()
                assertEquals(1, results.count { it == MoveExecutionResult.NotYourTurn })
                assertEquals(played.game.history, gameService.getGame(gameId).history)
            }
        }

    @Test
    fun `retries are bounded`() =
        runBlocking<Unit> {
            val (gameId, _) = startGame()
            var attempts = 0

            assertFailsWith<OptimisticLockingFailureException> {
                gameStore.update(gameId) { game ->
                    attempts++
                    runBlocking { gameStore.update(gameId) { GameChange(Unit, it) } }
                    GameChange(Unit, game)
                }
            }
            assertEquals(GameStore.MAX_ATTEMPTS, attempts)
        }

    private suspend fun moveAtOnce(
        player: AuthenticatedParticipant,
        moves: List<String>,
    ): List<MoveExecutionResult> =
        coroutineScope {
            moves.map { move -> async(Dispatchers.IO) { gamePlayService.executeMove(player, move) } }.awaitAll()
        }

    private suspend fun startGame(): Pair<Long, AuthenticatedParticipant> {
        val created = gameService.createGame()
        gameService.joinGame(created.joinToken.toString())
        return created.gameId to AuthenticatedParticipant(created.gameId, created.playerId, PlayerColor.WHITE)
    }
}
