package xyz.daaren.cheesse.domain.chess

import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GameOutcomeMappingTest {
    @Test
    fun `an ongoing game has no outcome`() {
        assertNull(ChessGameResult.Ongoing.toOutcome())
    }

    @Test
    fun `a win on the board is a checkmate`() {
        PlayerColor.entries.forEach { winner ->
            assertEquals(GameOutcome(winner, GameEndReason.CHECKMATE), ChessGameResult.Win(winner).toOutcome())
        }
    }

    @Test
    fun `draws have no winner and keep their reason`() {
        val reasons =
            mapOf(
                ChessGameResult.Draw.Stalemate to GameEndReason.STALEMATE,
                ChessGameResult.Draw.ThreefoldRepetition to GameEndReason.THREEFOLD_REPETITION,
                ChessGameResult.Draw.FiftyMoveRule to GameEndReason.FIFTY_MOVE_RULE,
                ChessGameResult.Draw.InsufficientMaterial to GameEndReason.INSUFFICIENT_MATERIAL,
            )
        reasons.forEach { (result, reason) -> assertEquals(GameOutcome(null, reason), result.toOutcome()) }
    }
}
