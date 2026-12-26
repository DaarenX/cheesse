package xyz.daaren.cheesse.persistence.game

import org.springframework.data.annotation.Id
import org.springframework.data.annotation.Version
import org.springframework.data.relational.core.mapping.Table
import xyz.daaren.cheesse.DEFAULT_FEN
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameStatus
import xyz.daaren.cheesse.api.PlayerColor
import java.time.Instant
import java.util.UUID

@Table("games")
data class GameEntity(
    @Id val id: Long? = null,
    val fen: String = DEFAULT_FEN,
    val pgn: String = "",
    val startFen: String = DEFAULT_FEN,
    val moveHistory: String = "",
    val joinToken: UUID,
    val whitePlayerId: Long? = null,
    val whitePlayerToken: UUID? = null,
    val blackPlayerId: Long? = null,
    val blackPlayerToken: UUID? = null,
    val status: GameStatus = GameStatus.WAITING,
    val winner: PlayerColor? = null,
    val endReason: GameEndReason? = null,
    val timeInitialMs: Long? = null,
    val timeIncrementMs: Long? = null,
    val whiteRemainingMs: Long? = null,
    val blackRemainingMs: Long? = null,
    val turnStartedAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = createdAt,
    // Nullable on purpose: Spring Data takes a non-null 0 for "new" and would insert instead of update.
    @Version val version: Long? = null,
)
