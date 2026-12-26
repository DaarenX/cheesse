package xyz.daaren.cheesse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import xyz.daaren.cheesse.data.settings.DataStoreSettingsRepository
import xyz.daaren.cheesse.data.settings.SettingsRepository
import xyz.daaren.cheesse.data.settings.fileSettingsStore
import xyz.daaren.cheesse.data.settings.settingsDirectory
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsFileTest {
    private val directory = Files.createTempDirectory("cheesse-settings").toFile()
    private val file = File(directory, "nested/settings.preferences_pb")

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun `the server URL survives a restart`() {
        restartedApp { it.saveServerUrl("https://example.com") }

        assertEquals("https://example.com", restartedApp { it.serverUrl() })
    }

    @Test
    fun `a corrupt file counts as empty and can be written again`() {
        file.parentFile.mkdirs()
        file.writeText("this is not a preferences file")

        assertNull(restartedApp { it.serverUrl() })

        restartedApp { it.saveServerUrl("https://example.com") }
        assertEquals("https://example.com", restartedApp { it.serverUrl() })
    }

    @Test
    fun `every system has its own place for settings`() {
        val home = "/home/me"
        assertEquals(File("/home/me/.config/cheesse"), settingsDirectory("Linux", home) { null })
        assertEquals(File("/config/cheesse"), settingsDirectory("Linux", home) { if (it == "XDG_CONFIG_HOME") "/config" else null })
        assertEquals(File("/home/me/Library/Application Support/Cheesse"), settingsDirectory("Mac OS X", home) { null })
        assertEquals(File("C:/Roaming/Cheesse"), settingsDirectory("Windows 11", home) { if (it == "APPDATA") "C:/Roaming" else null })
    }

    /** Only one store may exist per file, so the previous one ends with its scope. */
    private fun <T> restartedApp(action: suspend (SettingsRepository) -> T): T =
        runBlocking {
            val job = Job()
            val store = fileSettingsStore(file.path, CoroutineScope(Dispatchers.IO + job))
            action(DataStoreSettingsRepository(store)).also { job.cancelAndJoin() }
        }
}
