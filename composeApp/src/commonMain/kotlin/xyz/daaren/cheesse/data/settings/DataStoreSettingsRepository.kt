package xyz.daaren.cheesse.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import okio.Path.Companion.toPath
import xyz.daaren.cheesse.data.parseServerUrl

/** Settings are not worth a crash: whatever cannot be read counts as missing. */
class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository {
    override suspend fun serverUrl(): String? = orNull("read") { store.data.first()[ServerUrlKey] }?.let(::parseServerUrl)

    override suspend fun saveServerUrl(url: String) {
        orNull("save") { store.edit { it[ServerUrlKey] = url } }
    }

    private suspend fun <T> orNull(
        action: String,
        block: suspend () -> T,
    ): T? =
        try {
            block()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.error("Could not $action the settings", exception)
            null
        }

    private companion object {
        val ServerUrlKey = stringPreferencesKey("server_url")
    }
}

internal const val SETTINGS_FILE_NAME = "settings.preferences_pb"

/** Replaces unreadable data with empty settings. */
internal val resetCorruptSettings = ReplaceFileCorruptionHandler { emptyPreferences() }

/** There may only be one store per file. Missing directories are created. */
fun fileSettingsStore(
    path: String,
    scope: CoroutineScope,
): DataStore<Preferences> = PreferenceDataStoreFactory.createWithPath(resetCorruptSettings, scope = scope) { path.toPath() }

private val logger = KtorSimpleLogger("xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository")
