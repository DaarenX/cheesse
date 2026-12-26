package xyz.daaren.cheesse

import kotlinx.browser.localStorage
import kotlinx.coroutines.test.runTest
import org.w3c.dom.get
import org.w3c.dom.set
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import xyz.daaren.cheesse.data.settings.webSettingsStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WebSettingsTest {
    @Test
    fun `settings are kept in the local storage`() =
        runTest {
            localStorage.removeItem("test-saved")

            DataStoreSettingsRepository(webSettingsStore("test-saved")).saveServerUrl("https://example.com")

            assertNotNull(localStorage["test-saved"])
            assertEquals("https://example.com", DataStoreSettingsRepository(webSettingsStore("test-saved")).serverUrl())
        }

    @Test
    fun `unreadable data counts as empty`() =
        runTest {
            localStorage["test-broken"] = "%%%"

            assertNull(DataStoreSettingsRepository(webSettingsStore("test-broken")).serverUrl())
        }
}
