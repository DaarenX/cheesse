package xyz.daaren.cheesse.ui.settings

import cafe.adriel.voyager.core.model.ScreenModel
import kotlinx.coroutines.flow.StateFlow

interface SettingsViewModelApi : ScreenModel {
    val url: StateFlow<String>
    val uiState: StateFlow<SettingsUiState>

    fun saveUrl(url: String)

    fun dismissError()

    data class SettingsUiState(
        val error: String? = null,
        val isSaved: Boolean = false,
    )
}
