package xyz.daaren.cheesse

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import cheesse.composeapp.generated.resources.Res
import cheesse.composeapp.generated.resources.cheesse_icon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.compose.resources.painterResource
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import xyz.daaren.cheesse.data.settings.SETTINGS_FILE_NAME
import xyz.daaren.cheesse.data.settings.fileSettingsStore
import xyz.daaren.cheesse.data.settings.settingsDirectory
import xyz.daaren.cheesse.di.AppDependencies
import xyz.daaren.cheesse.ui.App

fun main() {
    val dependencies = desktopDependencies()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            icon = painterResource(Res.drawable.cheesse_icon),
            title = "Cheesse",
        ) {
            App(dependencies)
        }
    }
}

private fun desktopDependencies(): AppDependencies {
    val directory = settingsDirectory(System.getProperty("os.name"), System.getProperty("user.home"), System::getenv)
    val file = directory.resolve(SETTINGS_FILE_NAME)
    return AppDependencies { DataStoreSettingsRepository(fileSettingsStore(file.path, CoroutineScope(Dispatchers.IO + SupervisorJob()))) }
}
