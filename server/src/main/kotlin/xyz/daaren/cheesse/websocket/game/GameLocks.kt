package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.springframework.stereotype.Component

/**
 * Handles the events of one game one after the other, so that players receive messages in the order in which
 * the changes were saved. This only orders messages. Lost updates are prevented by the version in the database.
 *
 * Games share a fixed number of locks. Locks are not reentrant and must not be nested.
 */
@Component
class GameLocks {
    private val locks = List(LOCK_COUNT) { Mutex() }

    suspend fun <T> withLock(
        gameId: Long,
        action: suspend () -> T,
    ): T = locks[Math.floorMod(gameId, LOCK_COUNT)].withLock { action() }

    private companion object {
        const val LOCK_COUNT = 256
    }
}
