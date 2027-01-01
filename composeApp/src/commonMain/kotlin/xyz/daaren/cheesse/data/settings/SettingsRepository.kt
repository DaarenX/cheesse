package xyz.daaren.cheesse.data.settings

/** The settings that survive a restart of the app. */
interface SettingsRepository {
    /** Null if there is no usable value. */
    suspend fun serverUrl(): String?

    suspend fun saveServerUrl(url: String)
}

/** For tests and previews. */
class InMemorySettingsRepository(
    private var serverUrl: String? = null,
) : SettingsRepository {
    override suspend fun serverUrl(): String? = serverUrl

    override suspend fun saveServerUrl(url: String) {
        serverUrl = url
    }
}
