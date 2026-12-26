package xyz.daaren.cheesse.ui.settings

import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.parseServerUrl
import xyz.daaren.cheesse.ui.settings.SettingsViewModelApi.SettingsUiState

class SettingsViewModel(
    private val chessServerService: ChessServerService,
) : SettingsViewModelApi {
    override val url: StateFlow<String> = chessServerService.serverUrl

    private val _uiState = MutableStateFlow(SettingsUiState())
    override val uiState = _uiState.asStateFlow()

    override fun saveUrl(url: String) {
        val address = parseServerUrl(url)
        if (address == null) {
            _uiState.value = SettingsUiState(error = "Enter an address like https://chess.example.com")
            return
        }
        screenModelScope.launch {
            chessServerService.updateBaseUrl(address)
            _uiState.value = SettingsUiState(isSaved = true)
        }
    }

    override fun dismissError() {
        _uiState.value = SettingsUiState()
    }
}
