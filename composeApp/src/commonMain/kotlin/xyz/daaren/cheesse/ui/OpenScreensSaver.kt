package xyz.daaren.cheesse.ui

import androidx.compose.runtime.saveable.Saver
import cafe.adriel.voyager.core.annotation.ExperimentalVoyagerApi
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.lifecycle.JavaSerializable
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorSaver
import kotlin.jvm.Transient

/**
 * Keeps the open screens in memory only. A running game cannot be serialized, which Android would do with the default
 * saver whenever the app goes to the background. The screens survive that and a rotation, but not the end of the process.
 */
@OptIn(ExperimentalVoyagerApi::class, InternalVoyagerApi::class)
internal val openScreensSaver =
    NavigatorSaver { initialScreens, key, stateHolder, disposeBehavior, parent ->
        Saver<Navigator, Any>(
            save = { OpenScreens(it.items) },
            restore = { saved ->
                val screens = (saved as OpenScreens).screens ?: initialScreens
                Navigator(screens, key, stateHolder, disposeBehavior, parent)
            },
        )
    }

/** The [screens] are null once this has been serialized. */
private class OpenScreens(
    @Transient val screens: List<Screen>?,
) : JavaSerializable
