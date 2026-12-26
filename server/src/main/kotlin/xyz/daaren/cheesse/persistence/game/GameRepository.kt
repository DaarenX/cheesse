package xyz.daaren.cheesse.persistence.game

import kotlinx.coroutines.flow.Flow
import org.springframework.data.r2dbc.repository.Modifying
import org.springframework.data.r2dbc.repository.Query
import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import java.time.Instant
import java.util.UUID

/**
 * Saving an entity checks and increments its version. The custom updates below bypass that, so they
 * maintain `status`, `updated_at` and `version` themselves.
 */
interface GameRepository : CoroutineCrudRepository<GameEntity, Long> {
    @Query("SELECT * FROM games WHERE join_token = :joinToken")
    suspend fun findByJoinToken(joinToken: UUID): GameEntity?

    @Modifying
    @Query(
        """
        UPDATE games
        SET black_player_id = :playerId, black_player_token = :playerToken,
            status = 'ACTIVE', updated_at = :now, version = version + 1
        WHERE id = :gameId AND black_player_id IS NULL
        """,
    )
    suspend fun assignBlackPlayer(
        gameId: Long,
        playerId: Long,
        playerToken: UUID,
        now: Instant,
    ): Int

    @Modifying
    @Query(
        """
        UPDATE games
        SET white_player_id = :playerId, white_player_token = :playerToken,
            status = 'ACTIVE', updated_at = :now, version = version + 1
        WHERE id = :gameId AND white_player_id IS NULL
        """,
    )
    suspend fun assignWhitePlayer(
        gameId: Long,
        playerId: Long,
        playerToken: UUID,
        now: Instant,
    ): Int

    @Query(
        """
        SELECT * FROM games
        WHERE (status = 'WAITING' AND created_at < :lobbyCreatedBefore)
           OR (status = 'ACTIVE' AND updated_at < :gameUpdatedBefore)
        """,
    )
    fun findAbandoned(
        lobbyCreatedBefore: Instant,
        gameUpdatedBefore: Instant,
    ): Flow<GameEntity>

    @Modifying
    @Query("DELETE FROM games WHERE id = :gameId AND status = 'WAITING' AND created_at < :createdBefore")
    suspend fun deleteLobby(
        gameId: Long,
        createdBefore: Instant,
    ): Int

    @Modifying
    @Query("DELETE FROM games WHERE id = :gameId AND status = 'ACTIVE' AND updated_at < :updatedBefore")
    suspend fun deleteInactiveGame(
        gameId: Long,
        updatedBefore: Instant,
    ): Int
}
