package xyz.daaren.cheesse

import kotlinx.coroutines.runBlocking
import org.springframework.beans.factory.annotation.Autowired
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.AuthenticatedParticipant
import xyz.daaren.cheesse.domain.game.CreatedGame
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.domain.game.GameService
import xyz.daaren.cheesse.domain.game.JoinedGame
import xyz.daaren.cheesse.domain.game.MoveExecutionResult
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

class GameRepetitionIntegrationTest : ServerIntegrationTest() {
    // The start position occurs for the third time after the last move.
    private val knightShuffle = listOf("g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1", "f6g8")

    @Autowired
    private lateinit var gameService: GameService

    @Autowired
    private lateinit var gamePlayService: GamePlayService

    @Test
    fun `move history is persisted across moves`() =
        runBlocking {
            val (created, joined) = startGame()
            playMoves(created, joined, listOf("e2e4", "e7e5"))

            val game = gameService.getGame(created.gameId)
            assertEquals(listOf("e2e4", "e7e5"), game.history.movesUci)
            assertEquals("e4 e5", game.pgn)
        }

    @Test
    fun `server rejects moves after a threefold repetition`() =
        runBlocking {
            val (created, joined) = startGame()
            playMoves(created, joined, knightShuffle)

            val result = gamePlayService.executeMove(created.asParticipant(), "e2e4")
            assertEquals(MoveExecutionResult.GameOver(GameOutcome(null, GameEndReason.THREEFOLD_REPETITION)), result)
        }

    @Test
    fun `websocket replies with an error to moves after the game is over`() {
        val (created, joined) = runBlocking { startGame().also { playMoves(it.first, it.second, knightShuffle) } }

        val white = connect(created.gameId, created.playerToken.toString())
        white.sendMove("e2e4")

        assertContains(white.await<ServerMessage.Error>().message, "Game is over")
        assertEquals(knightShuffle, runBlocking { gameService.getGame(joined.gameId).history.movesUci })
    }

    private suspend fun startGame(): Pair<CreatedGame, JoinedGame> {
        val created = gameService.createGame(GameColorPreference.WHITE)
        return created to gameService.joinGame(created.joinToken.toString())
    }

    private suspend fun playMoves(
        white: CreatedGame,
        black: JoinedGame,
        moves: List<String>,
    ) {
        moves.forEachIndexed { index, moveUci ->
            val player = if (index % 2 == 0) white.asParticipant() else black.asParticipant()
            assertIs<MoveExecutionResult.Success>(gamePlayService.executeMove(player, moveUci))
        }
    }

    private fun CreatedGame.asParticipant() = AuthenticatedParticipant(gameId, playerId, color)

    private fun JoinedGame.asParticipant() = AuthenticatedParticipant(gameId, playerId, color)
}
