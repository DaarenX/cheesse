package xyz.daaren.cheesse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.SaverScope
import cafe.adriel.voyager.core.annotation.ExperimentalVoyagerApi
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorDisposeBehavior
import xyz.daaren.cheesse.data.OfflineGameSession
import xyz.daaren.cheesse.ui.game.GameScreen
import xyz.daaren.cheesse.ui.menu.HomeScreen
import xyz.daaren.cheesse.ui.openScreensSaver
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

/** Android saves the open screens when the app goes to the background, using Java serialization. */
@OptIn(InternalVoyagerApi::class, ExperimentalVoyagerApi::class)
class OpenScreensSaverTest {
    private val home = HomeScreen()
    private val game = GameScreen(OfflineGameSession())
    private val behavior = NavigatorDisposeBehavior()
    private val saver = openScreensSaver.saver(listOf(home), "key", NoStateHolder, behavior, null)

    @Test
    fun `a running game survives a rotation`() {
        assertEquals(listOf(home, game), restore(save()))
    }

    @Test
    fun `the app starts with the menu after Android ended it during a game`() {
        assertEquals(listOf<Screen>(home), restore(writeAndRead(save())))
    }

    private fun save(): Any {
        val navigator = Navigator(listOf(home, game), "key", NoStateHolder, behavior)
        return with(saver) { SaverScope { true }.save(navigator) }!!
    }

    private fun restore(saved: Any): List<Screen> = saver.restore(saved)!!.items

    private fun writeAndRead(value: Any): Any {
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(value) }.toByteArray()
        return ObjectInputStream(ByteArrayInputStream(bytes)).readObject()
    }

    private object NoStateHolder : SaveableStateHolder {
        @Composable
        override fun SaveableStateProvider(
            key: Any,
            content: @Composable () -> Unit,
        ) = content()

        override fun removeState(key: Any) = Unit
    }
}
