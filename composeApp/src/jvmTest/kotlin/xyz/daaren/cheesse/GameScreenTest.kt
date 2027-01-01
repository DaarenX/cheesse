package xyz.daaren.cheesse

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.Navigator
import org.kodein.di.compose.withDI
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.di.AppDependencies
import xyz.daaren.cheesse.ui.game.GameScreen
import xyz.daaren.cheesse.ui.theme.CheesseTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class GameScreenTest {
    private val session = OfflineGameSession()

    @Test
    fun `the arrow keys step through the moves`() =
        screenTest(Landscape, "e2e4", "e7e5", "g1f3") {
            press(Key.DirectionLeft)
            assertShown("e5")
            press(Key.DirectionLeft)
            press(Key.DirectionRight)
            press(Key.DirectionRight)
            press(Key.DirectionRight)
            assertShown("Nf3")
        }

    @Test
    fun `the arrow keys still work after using the buttons`() =
        screenTest(Portrait, "e2e4", "e7e5", "g1f3") {
            onNodeWithContentDescription("Previous move").performClick()
            assertShown("e5")
            press(Key.DirectionLeft)
            assertShown("e4")
            onNodeWithContentDescription("Latest position").performClick()
            assertShown("Nf3")
            onNodeWithContentDescription("Next move").assertIsNotEnabled()
        }

    @Test
    fun `clicking a move shows its position`() =
        screenTest(Landscape, "e2e4", "e7e5", "g1f3") {
            onNodeWithText("e4").performClick()
            assertShown("e4")
        }

    @Test
    fun `the newest move of a long game is visible`() {
        val pawns = arrayOf("a7a6", "a2a3", "b7b6", "b2b3", "c7c6", "c2c4", "d7d6", "d2d3", "e7e6", "e2e3", "f7f6", "h2h4")
        val moves = arrayOf("g1f3", "g8f6", "f3g1", "f6g8", "b1c3") + pawns
        listOf(Landscape, Portrait).forEach { size -> screenTest(size, *moves) { onNodeWithText("h4").assertIsDisplayed() } }
    }

    @Test
    fun `the result does not appear again while browsing`() =
        screenTest(Landscape, "f2f3", "e7e5", "g2g4", "d8h4") {
            onNodeWithText("View board").performClick()
            onNodeWithContentDescription("First position").performClick()
            onNodeWithContentDescription("Latest position").performClick()
            onNodeWithText("Black wins!").assertDoesNotExist()
        }

    @Test
    fun `undo returns to the previous position and stops at the start`() =
        screenTest(Portrait, "e2e4") {
            onNodeWithContentDescription("Undo last move").performClick()
            waitForIdle()
            assertEquals(emptyList(), session.state.value.history.movesUci)
            onNodeWithContentDescription("Undo last move").assertIsNotEnabled()
        }

    private fun screenTest(
        size: DpSize,
        vararg moves: String,
        test: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        val game =
            OfflineGameSession().takeIf {
                session.state.value.history.movesUci
                    .isNotEmpty()
            } ?: session
        moves.forEach(game::sendMove)
        setContent {
            withDI(AppDependencies().di) { CheesseTheme { Surface(Modifier.size(size)) { Navigator(GameScreen(game)) } } }
        }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.press(key: Key) {
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.assertShown(san: String) {
        waitForIdle()
        val selected = onNode(hasText(san)).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Selected) { false }
        assertEquals(true, selected, "$san is shown")
    }

    private companion object {
        val Landscape = DpSize(1000.dp, 600.dp)
        val Portrait = DpSize(360.dp, 760.dp)
    }
}
