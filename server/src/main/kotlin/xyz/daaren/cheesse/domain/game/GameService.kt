package xyz.daaren.cheesse.domain.game

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.daaren.cheesse.api.GameColorPreference
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.TimeControl
import xyz.daaren.cheesse.persistence.game.GameEntity
import xyz.daaren.cheesse.persistence.game.GameRepository
import xyz.daaren.cheesse.persistence.game.toDomainModel
import xyz.daaren.cheesse.persistence.game.withClock
import java.security.SecureRandom
import java.time.Clock
import java.util.UUID

/** Creates, joins and looks up games. Playing them is up to [GamePlayService]. */
@Service
class GameService(
    private val gameRepository: GameRepository,
    private val gameStore: GameStore,
    private val clock: Clock,
) {
    private val logger = LoggerFactory.getLogger(GameService::class.java)
    private val secureRandom = SecureRandom()

    suspend fun getGame(id: Long): Game = gameStore.find(id) ?: throw GameNotFoundException(id)

    @Transactional
    suspend fun createGame(
        colorPreference: GameColorPreference = GameColorPreference.WHITE,
        timeControl: TimeControl? = null,
    ): CreatedGame {
        val clock = timeControl?.requireValid()?.let { GameClock(it) }
        val color = resolveColor(colorPreference)
        val seat = newSeat()
        val game = gameRepository.save(newGame(color, seat).withClock(clock))
        val gameId = game.id ?: error("Saved game has no id")
        logger.info("game created id: {} joinToken: {}", gameId, game.joinToken)

        return CreatedGame(
            gameId = gameId,
            joinToken = game.joinToken,
            playerId = seat.playerId,
            playerToken = seat.playerToken,
            color = color,
            timeControl = timeControl,
        )
    }

    @Transactional
    suspend fun joinGame(token: String): JoinedGame {
        val game =
            parseToken(token)?.let { gameRepository.findByJoinToken(it) }?.toDomainModel()
                ?: throw GameNotFoundException(token)
        val color = PlayerColor.entries.firstOrNull { game.seat(it) == null } ?: throw GameFullException(game.id)
        val seat = newSeat()

        if (assignSeat(game.id, color, seat) != 1) {
            throw GameFullException(game.id)
        }

        return JoinedGame(game.id, seat.playerId, seat.playerToken, color, game.clock?.control)
    }

    suspend fun authenticateParticipant(
        gameId: Long,
        playerToken: String,
    ): AuthenticatedParticipant? {
        val game = gameStore.find(gameId) ?: return null
        val color = PlayerColor.entries.firstOrNull { game.seat(it)?.playerToken?.toString() == playerToken } ?: return null
        return game.seat(color)?.let { AuthenticatedParticipant(gameId = gameId, playerId = it.playerId, color = color) }
    }

    private fun resolveColor(preference: GameColorPreference): PlayerColor =
        when (preference) {
            GameColorPreference.WHITE -> PlayerColor.WHITE
            GameColorPreference.BLACK -> PlayerColor.BLACK
            GameColorPreference.RANDOM -> PlayerColor.entries[secureRandom.nextInt(PlayerColor.entries.size)]
        }

    private fun newGame(
        color: PlayerColor,
        seat: PlayerSeat,
    ): GameEntity {
        val game = GameEntity(joinToken = UUID.randomUUID(), createdAt = clock.instant())
        return when (color) {
            PlayerColor.WHITE -> game.copy(whitePlayerId = seat.playerId, whitePlayerToken = seat.playerToken)
            PlayerColor.BLACK -> game.copy(blackPlayerId = seat.playerId, blackPlayerToken = seat.playerToken)
        }
    }

    private suspend fun assignSeat(
        gameId: Long,
        color: PlayerColor,
        seat: PlayerSeat,
    ): Int =
        when (color) {
            PlayerColor.WHITE -> gameRepository.assignWhitePlayer(gameId, seat.playerId, seat.playerToken, clock.instant())
            PlayerColor.BLACK -> gameRepository.assignBlackPlayer(gameId, seat.playerId, seat.playerToken, clock.instant())
        }

    private fun newSeat() = PlayerSeat(playerId = secureRandom.nextLong(1, Long.MAX_VALUE), playerToken = UUID.randomUUID())

    private fun parseToken(token: String): UUID? = runCatching { UUID.fromString(token) }.getOrNull()
}
