package xyz.daaren.cheesse

import xyz.daaren.cheesse.ui.game.GameExit
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameExitTest {
    private val exit = GameExit()

    @Test
    fun `a game that is not running can be left at once`() {
        assertTrue(exit.request())
        assertFalse(exit.isConfirming)
    }

    @Test
    fun `leaving a running game asks first`() {
        exit.needsConfirmation = true

        assertFalse(exit.request())

        assertTrue(exit.isConfirming)
    }

    @Test
    fun `the question disappears when the game ends`() {
        exit.needsConfirmation = true
        exit.request()

        exit.needsConfirmation = false

        assertFalse(exit.isConfirming)
        assertTrue(exit.request())
    }
}
