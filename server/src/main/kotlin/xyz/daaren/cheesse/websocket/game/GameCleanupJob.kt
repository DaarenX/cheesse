package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.config.CleanupProperties
import xyz.daaren.cheesse.domain.game.GamePlayService
import xyz.daaren.cheesse.persistence.game.GameEntity
import xyz.daaren.cheesse.persistence.game.GameRepository
import java.time.Clock
import java.time.Instant

/** Deletes lobbies nobody joined and games nobody finished. Finished games and games with a connected player stay. */
@Component
class GameCleanupJob(
    private val gameRepository: GameRepository,
    private val gamePlayService: GamePlayService,
    private val connections: GameConnectionRegistry,
    private val locks: GameLocks,
    private val properties: CleanupProperties,
    private val clock: Clock,
) {
    private val logger = LoggerFactory.getLogger(GameCleanupJob::class.java)

    @Scheduled(initialDelayString = "1m", fixedDelayString = "\${cheesse.cleanup.interval:1h}")
    suspend fun deleteAbandonedGames() {
        val now = clock.instant()
        val limits = AgeLimits(lobbyCreatedBefore = now - properties.lobbyAge, gameUpdatedBefore = now - properties.gameAge)
        val candidates = gameRepository.findAbandoned(limits.lobbyCreatedBefore, limits.gameUpdatedBefore).toList()
        val deleted = candidates.sumOf { tryDelete(it, limits) }
        if (deleted > 0) logger.info("Deleted {} abandoned games", deleted)
    }

    /** One broken game must not keep the others from being deleted. */
    private suspend fun tryDelete(
        game: GameEntity,
        limits: AgeLimits,
    ): Int =
        try {
            val gameId = game.id ?: error("Loaded game has no id")
            locks.withLock(gameId) { if (isAnyoneConnected(gameId)) 0 else delete(gameId, game.status, limits) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.error("Could not clean up game {}", game.id, exception)
            0
        }

    private fun isAnyoneConnected(gameId: Long) = PlayerColor.entries.any { connections.isConnected(gameId, it) }

    /** The queries check status and age again, because players can join or move in the meantime. */
    private suspend fun delete(
        gameId: Long,
        status: GameStatus,
        limits: AgeLimits,
    ): Int =
        when {
            status == GameStatus.WAITING -> gameRepository.deleteLobby(gameId, limits.lobbyCreatedBefore)
            gamePlayService.settle(gameId) != null -> 0
            else -> gameRepository.deleteInactiveGame(gameId, limits.gameUpdatedBefore)
        }

    private class AgeLimits(
        val lobbyCreatedBefore: Instant,
        val gameUpdatedBefore: Instant,
    )
}
