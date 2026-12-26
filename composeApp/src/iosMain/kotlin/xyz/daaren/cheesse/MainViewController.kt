package xyz.daaren.cheesse

import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import xyz.daaren.cheesse.data.settings.InMemorySettingsRepository
import xyz.daaren.cheesse.data.settings.SETTINGS_FILE_NAME
import xyz.daaren.cheesse.data.settings.SettingsRepository
import xyz.daaren.cheesse.data.settings.fileSettingsStore
import xyz.daaren.cheesse.di.AppDependencies
import xyz.daaren.cheesse.ui.App

private val dependencies = AppDependencies { settingsRepository() }

@Suppress("ktlint:standard:function-naming")
fun MainViewController() = ComposeUIViewController { App(dependencies) }

@OptIn(ExperimentalForeignApi::class)
private fun settingsRepository(): SettingsRepository {
    val directory =
        NSFileManager.defaultManager
            .URLForDirectory(NSApplicationSupportDirectory, NSUserDomainMask, appropriateForURL = null, create = true, error = null)
            ?.path ?: return InMemorySettingsRepository()
    val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    return DataStoreSettingsRepository(fileSettingsStore("$directory/$SETTINGS_FILE_NAME", scope))
}
