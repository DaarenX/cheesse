package xyz.daaren.cheesse

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.domain.chess.ChessGameHistory
import xyz.daaren.cheesse.ui.game.GameScreenModel
import xyz.daaren.cheesse.ui.game.board.Chessboard
import xyz.daaren.cheesse.ui.theme.CheesseTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BoardInteractionTest {
    private var rotation = PlayerColor.WHITE
    private var startFen = DEFAULT_FEN
    private val session by lazy { OfflineGameSession(initialHistory = ChessGameHistory(startFen)) }
    private val model by lazy { GameScreenModel(session) }

    @Test
    fun `two clicks make a move`() =
        boardTest {
            click("e2")
            click("e4")
            assertMoves("e2e4")
        }

    @Test
    fun `two taps make a move`() =
        boardTest {
            tap("g1")
            tap("f3")
            assertMoves("g1f3")
        }

    @Test
    fun `a click on the rotated board hits the square drawn there`() {
        rotation = PlayerColor.BLACK
        boardTest {
            click("e2")
            click("e4")
            assertMoves("e2e4")
        }
    }

    @Test
    fun `a click that moves the mouse a little still selects and deselects`() =
        boardTest {
            drag("e2", "e2")
            click("e4")
            assertMoves("e2e4")
            drag("e7", "e7")
            drag("e7", "e7")
            click("e5")
            assertMoves("e2e4")
        }

    @Test
    fun `dragging still works, also right after a click`() =
        boardTest {
            drag("e2", "e4")
            click("e7")
            drag("d7", "d5")
            click("e4")
            click("d5")
            assertMoves("e2e4", "d7d5", "e4d5")
        }

    @Test
    fun `clicking elsewhere clears the selection`() =
        boardTest {
            click("e2")
            click("e6")
            click("e4")
            assertMoves()
        }

    @Test
    fun `a clicked promotion asks for the piece and can be dismissed`() {
        startFen = "8/P6k/8/8/8/8/8/K7 w - - 0 1"
        boardTest {
            click("a7")
            click("a8")
            onNodeWithText("Promote pawn").assertExists()
            assertMoves()
            onNodeWithContentDescription("white knight").performClick()
            assertMoves("a7a8n")
        }
    }

    private fun boardTest(test: ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setContent {
                val state by model.gameState.collectAsState()
                CheesseTheme { Chessboard(state, rotation, model::makeMove, Modifier.size(BOARD.dp).testTag("board")) }
            }
            test()
        }

    private fun ComposeUiTest.click(square: String) {
        onNodeWithTag("board").performMouseInput { click(center(square, density)) }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(square: String) {
        onNodeWithTag("board").performTouchInput { click(center(square, density)) }
        waitForIdle()
    }

    /** Within one square, this is a click with a shaky hand. */
    private fun ComposeUiTest.drag(
        from: String,
        to: String,
    ) {
        onNodeWithTag("board").performMouseInput {
            moveTo(center(from, density))
            press()
            moveBy(Offset(2f, 2f))
            moveBy(Offset(2f, 2f))
            moveTo(center(to, density) + Offset(3f, 3f))
            release()
        }
        waitForIdle()
    }

    private fun center(
        square: String,
        density: Float,
    ): Offset {
        val col = square[0] - 'a'
        val row = '8' - square[1]
        val isWhite = rotation == PlayerColor.WHITE
        val squareSize = (BOARD - 2 * FRAME) / 8
        return Offset(if (isWhite) col + 0.5f else 7.5f - col, if (isWhite) row + 0.5f else 7.5f - row)
            .times(squareSize)
            .plus(Offset(FRAME, FRAME))
            .times(density)
    }

    private fun assertMoves(vararg moves: String) = assertEquals(moves.toList(), session.state.value.history.movesUci)

    private companion object {
        const val BOARD = 412f
        const val FRAME = 6f
    }
}
