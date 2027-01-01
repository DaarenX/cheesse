package xyz.daaren.cheesse

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import xyz.daaren.cheesse.data.TakebackStatus
import xyz.daaren.cheesse.ui.game.TakebackPrompt
import xyz.daaren.cheesse.ui.theme.CheesseTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TakebackPromptTest {
    private var status by mutableStateOf(TakebackStatus.NONE)
    private val answers = mutableListOf<Boolean>()

    @Test
    fun `the opponent can accept or decline`() =
        runComposeUiTest {
            status = TakebackStatus.OFFERED
            setContent { CheesseTheme { TakebackPrompt(status, answers::add) } }

            onNodeWithText("Accept").performClick()
            onNodeWithText("Decline").performClick()

            assertEquals(listOf(true, false), answers)
        }

    @Test
    fun `the requester sees the result for a moment`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent { CheesseTheme { TakebackPrompt(status, answers::add) } }
            status = TakebackStatus.REQUESTED
            mainClock.advanceTimeBy(500)
            onNodeWithText("Takeback requested…").assertExists()

            status = TakebackStatus.DECLINED
            mainClock.advanceTimeBy(500)
            onNodeWithText("Takeback declined").assertExists()

            mainClock.advanceTimeBy(5_000)
            onNodeWithText("Takeback declined").assertDoesNotExist()
        }
}
