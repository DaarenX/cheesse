package xyz.daaren.cheesse

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsRepositoryTest {
    private class InMemoryStore(
        initial: Preferences = emptyPreferences(),
    ) : DataStore<Preferences> {
        override val data = MutableStateFlow(initial)

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private object BrokenStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("disk error") }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = throw IOException("disk full")
    }

    @Test
    fun `there is no server URL at first`() =
        runTest {
            assertNull(DataStoreSettingsRepository(InMemoryStore()).serverUrl())
        }

    @Test
    fun `a saved server URL is found again`() =
        runTest {
            val store = InMemoryStore()

            DataStoreSettingsRepository(store).saveServerUrl("https://example.com")

            assertEquals("https://example.com", DataStoreSettingsRepository(store).serverUrl())
        }

    @Test
    fun `an invalid saved URL is ignored`() =
        runTest {
            val store = InMemoryStore(preferencesOf(stringPreferencesKey("server_url") to "nonsense"))

            assertNull(DataStoreSettingsRepository(store).serverUrl())
        }

    @Test
    fun `storage errors do not crash the app`() =
        runTest {
            val repository = DataStoreSettingsRepository(BrokenStore)

            repository.saveServerUrl("https://example.com")

            assertNull(repository.serverUrl())
        }
}
