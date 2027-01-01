package xyz.daaren.cheesse

import kotlinx.coroutines.runBlocking
import org.springframework.beans.factory.annotation.Autowired
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.persistence.game.GameEntity
import xyz.daaren.cheesse.persistence.game.GameRepository
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The shortest allowed game takes a minute, so these tests shorten the remaining time in the database. */
class GameClockIntegrationTest : ServerIntegrationTest() {
    @Autowired
    private lateinit var gameRepository: GameRepository

    @Test
    fun `the clock of white starts when both players are connected`() {
        val game = timedGame()
        val white = connect(game.id, game.white.playerToken)
        assertNull(white.expect<ServerMessage.Snapshot>().clock?.running)

        val black = connect(game.id, game.black.playerToken)

        listOf(white, black).forEach { assertEquals(PlayerColor.WHITE, it.await<ServerMessage.Snapshot>().clock?.running) }
        listOf(white, black).forEach { it.expect<ServerMessage.GameStart>() }
    }

    @Test
    fun `a move deducts the used time, adds the increment and switches the clock`() {
        val players = connectPlayers(timedGame())
        Thread.sleep(200)

        players.white.sendMove("e2e4")

        players.forEach {
            val clock = it.expect<ServerMessage.Move>().clock!!
            assertTrue(clock.whiteMs in 60_000L..61_850L, "$clock")
            assertTrue(clock.blackMs in 59_000L..60_000L, "$clock")
            assertEquals(PlayerColor.BLACK, clock.running)
        }
    }

    @Test
    fun `white loses when the time runs out`() {
        val game = timedGame { it.copy(whiteRemainingMs = 400) }

        val players = connectPlayers(game)

        assertTimeout(game, players, winner = PlayerColor.BLACK)
    }

    @Test
    fun `black loses when the time runs out, even while disconnected`() {
        val game = timedGame { it.copy(blackRemainingMs = 600) }
        val players = connectPlayers(game).also { it.play("e2e4") }
        players.black.close()
        players.white.expect<ServerMessage.PlayerPresence>()

        val outcome = players.white.expect<ServerMessage.GameEnded>().outcome

        assertEquals(GameOutcome(PlayerColor.WHITE, GameEndReason.TIMEOUT), outcome)
    }

    @Test
    fun `a timeout against a lone king is a draw`() {
        val position = "4k3/8/8/8/8/8/4P3/4K3 w - - 0 1"
        val game = timedGame { it.copy(fen = position, startFen = position, whiteRemainingMs = 400) }

        assertTimeout(game, connectPlayers(game), winner = null)
    }

    @Test
    fun `a move after the flag has fallen counts as a timeout`() {
        val game = timedGame()
        val players = connectPlayers(game)
        // The timer still assumes that a minute is left.
        change(game.id) { it.copy(turnStartedAt = Instant.now().minusSeconds(90)) }

        players.white.sendMove("e2e4")

        assertTimeout(game, players, winner = PlayerColor.BLACK)
        assertEquals("", runBlocking { gameRepository.findById(game.id)!!.moveHistory })
    }

    @Test
    fun `a game that expired while the server was down ends on the next connect`() {
        val game = timedGame { it.copy(turnStartedAt = Instant.now().minusSeconds(3600)) }

        val snapshot = connect(game.id, game.black.playerToken).expect<ServerMessage.Snapshot>()

        assertEquals(GameOutcome(PlayerColor.BLACK, GameEndReason.TIMEOUT), snapshot.outcome)
        assertEquals(0, snapshot.clock?.whiteMs)
        assertEquals(GameStatus.FINISHED, api.getGame(game.id).status)
    }

    @Test
    fun `a running clock is watched again after a restart`() {
        val game = timedGame { it.copy(turnStartedAt = Instant.now().minusMillis(58_500)) }
        val black = connect(game.id, game.black.playerToken)
        assertNull(black.expect<ServerMessage.Snapshot>().outcome)

        assertEquals(GameEndReason.TIMEOUT, black.expect<ServerMessage.GameEnded>().outcome.reason)
    }

    @Test
    fun `the clock stops when the game ends`() {
        val game = timedGame { it.copy(whiteRemainingMs = 1_000) }
        val players = connectPlayers(game)

        players.white.send(ClientMessage.Resign)

        players.forEach { assertEquals(GameEndReason.RESIGNATION, it.expect<ServerMessage.GameEnded>().outcome.reason) }
        players.black.expectNothing(millis = 1_300)
        val clock = connect(game.id, game.white.playerToken).expect<ServerMessage.Snapshot>().clock!!
        assertNull(clock.running)
        assertTrue(clock.whiteMs in 1L..1_000L, "$clock")
    }

    @Test
    fun `a takeback returns no time and starts the clock of the requester`() {
        val players = connectPlayers(timedGame()).also { it.play("e2e4") }
        Thread.sleep(200)
        players.white.send(ClientMessage.RequestTakeback)
        players.black.expect<ServerMessage.TakebackRequested>()
        players.black.send(ClientMessage.RespondTakeback(accept = true))

        val clock = players.white.await<ServerMessage.Move>().clock!!

        assertEquals(PlayerColor.WHITE, clock.running)
        assertTrue(clock.blackMs in 59_000L..59_800L, "$clock")
        assertTrue(clock.whiteMs in 61_000L..62_000L, "$clock")
    }

    @Test
    fun `the requester can lose on time after a takeback`() {
        val game = timedGame { it.copy(whiteRemainingMs = 1_500) }
        val players = connectPlayers(game).also { it.play("e2e4") }
        change(game.id) { it.copy(whiteRemainingMs = 400) }
        players.white.send(ClientMessage.RequestTakeback)
        players.black.expect<ServerMessage.TakebackRequested>()

        players.black.send(ClientMessage.RespondTakeback(accept = true))

        val outcome = players.white.await<ServerMessage.GameEnded>().outcome
        assertEquals(GameOutcome(PlayerColor.BLACK, GameEndReason.TIMEOUT), outcome)
    }

    private fun timedGame(change: (GameEntity) -> GameEntity = { it }): StartedGame =
        api.startGame(TimeControl(initialMs = 60_000, incrementMs = 2_000)).also { change(it.id, change) }

    private fun change(
        gameId: Long,
        change: (GameEntity) -> GameEntity,
    ) = runBlocking { gameRepository.save(change(gameRepository.findById(gameId)!!)) }

    private fun assertTimeout(
        game: StartedGame,
        players: ConnectedPlayers,
        winner: PlayerColor?,
    ) {
        val outcome = GameOutcome(winner, GameEndReason.TIMEOUT)
        players.forEach { assertEquals(outcome, it.expect<ServerMessage.GameEnded>().outcome) }
        assertEquals(outcome, api.getGame(game.id).outcome)
    }
}
