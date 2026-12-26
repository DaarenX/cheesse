package xyz.daaren.cheesse

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.window
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import xyz.daaren.cheesse.data.settings.webSettingsStore
import xyz.daaren.cheesse.di.AppDependencies
import xyz.daaren.cheesse.ui.App

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val dependencies = AppDependencies { DataStoreSettingsRepository(webSettingsStore("cheesse-settings")) }
    takeLobbyLink()?.let(dependencies::openLobbyLink)
    ComposeViewport {
        App(dependencies)
    }
}

/** Removes the link from the address, so that a reload does not try to join again. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun takeLobbyLink(): String? {
    val location = window.location
    if (location.hash.length <= 1) return null
    val link = location.hash
    window.history.replaceState(null, "", location.pathname + location.search)
    return link
}
