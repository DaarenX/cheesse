package xyz.daaren.cheesse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import xyz.daaren.cheesse.ui.settings.SettingsViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val server = FakeChessServerService(FakeGameSessionConnection())
    private val viewModel by lazy { SettingsViewModel(server) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a valid URL is saved in its normal form`() =
        runTest {
            viewModel.saveUrl("https://Example.com/")

            viewModel.uiState.first { it.isSaved }
            assertEquals("https://example.com", server.serverUrl.value)
        }

    @Test
    fun `an invalid URL is not saved and shows an error until it is edited`() {
        viewModel.saveUrl("example.com")

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSaved)
        assertEquals("http://localhost", server.serverUrl.value)

        viewModel.dismissError()
        assertNull(viewModel.uiState.value.error)
    }
}
