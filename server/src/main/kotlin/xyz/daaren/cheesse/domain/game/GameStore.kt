package xyz.daaren.cheesse.domain.game

import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.stereotype.Component
import xyz.daaren.cheesse.persistence.game.GameEntity
import xyz.daaren.cheesse.persistence.game.GameRepository
import xyz.daaren.cheesse.persistence.game.toDomainModel
import xyz.daaren.cheesse.persistence.game.withStateOf
import java.time.Clock

/** The [result] of evaluating a game, and its new state if it has to be saved. */
data class GameChange<out R>(
    val result: R,
    val updated: Game? = null,
)

/** Loads and saves games with optimistic locking, so that concurrent writes are never lost. */
@Component
class GameStore(
    private val gameRepository: GameRepository,
    private val clock: Clock,
) {
    suspend fun find(gameId: Long): Game? = gameRepository.findById(gameId)?.toDomainModel()

    /**
     * Applies [change] to the current state of a game, or returns null if the game does not exist.
     * When another write gets in between, the game is reloaded and [change] is evaluated again.
     */
    suspend fun <R> update(
        gameId: Long,
        change: (Game) -> GameChange<R>,
    ): R? {
        repeat(MAX_ATTEMPTS) {
            val entity = gameRepository.findById(gameId) ?: return null
            val (result, updated) = change(entity.toDomainModel())
            if (updated == null || trySave(entity.withStateOf(updated))) return result
        }
        throw OptimisticLockingFailureException("Game $gameId was changed concurrently $MAX_ATTEMPTS times")
    }

    private suspend fun trySave(entity: GameEntity): Boolean =
        try {
            gameRepository.save(entity.copy(updatedAt = clock.instant()))
            true
        } catch (_: OptimisticLockingFailureException) {
            false
        }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
