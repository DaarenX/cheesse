package xyz.daaren.cheesse

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import xyz.daaren.cheesse.data.settings.SETTINGS_FILE_NAME
import xyz.daaren.cheesse.data.settings.fileSettingsStore
import xyz.daaren.cheesse.di.AppDependencies

fun androidDependencies(context: Context): AppDependencies {
    val file = context.filesDir.resolve("datastore/$SETTINGS_FILE_NAME")
    return AppDependencies { DataStoreSettingsRepository(fileSettingsStore(file.path, CoroutineScope(Dispatchers.IO + SupervisorJob()))) }
}
