package xyz.daaren.cheesse.persistence.game

import org.springframework.data.annotation.Id
import org.springframework.data.relational.core.mapping.Table
import xyz.daaren.cheesse.DEFAULT_FEN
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
)
