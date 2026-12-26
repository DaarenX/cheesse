package xyz.daaren.cheesse.websocket.game

import org.springframework.stereotype.Component
import xyz.daaren.cheesse.domain.game.Game
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.domain.game.GameService
import xyz.daaren.cheesse.domain.game.GameTimekeeper
import kotlin.time.Duration

/** Ends games when a clock reaches zero, without waiting for a message. Callers hold the lock of the game. */
@Component
class GameClockMonitor(
    private val gameService: GameService,
    private val gamePlayService: GamePlayService,
    private val timekeeper: GameTimekeeper,
    private val timers: GameTimers,
    private val announcer: GameEndAnnouncer,
) {
    /** Returns the game with a running clock, or null if there was nothing to start. */
    suspend fun start(game: Game): Game? = gamePlayService.startClock(game.id)?.also { watch(it) }

    /** Makes sure that the game ends as soon as its time is up. Has to be called whenever the clock changes. */
    fun watch(game: Game) {
        val timeLeft = timekeeper.timeLeft(game) ?: return
        timers.start(GameTimer(game.id, GameTimer.Purpose.CLOCK), timeLeft) { check(gameService.getGame(game.id)) }
    }

    /**
     * Ends the game if its time is up, which may have happened while the server was down. Otherwise keeps watching it.
     * Returns the resulting game.
     */
    suspend fun check(game: Game): Game {
        val timeLeft = timekeeper.timeLeft(game)
        if (timeLeft == null || timeLeft > Duration.ZERO) return game.also { watch(it) }
        gamePlayService.timeOut(game.id)?.let { announcer.gameEnded(game.id, it) }
        return gameService.getGame(game.id)
    }
}
