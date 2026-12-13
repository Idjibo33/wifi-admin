package dev.wifiadmin.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.wifiadmin.app.data.RouterRepository
import dev.wifiadmin.app.data.SettingsStorage
import dev.wifiadmin.app.data.SettingsStore
import dev.wifiadmin.app.data.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The state of the settings screen. */
data class SettingsUiState(
    val username: String = SettingsStore.DEFAULT_USERNAME,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isSaving: Boolean = false,
    val savedConfirmation: Boolean = false
)

/**
 * Drives the settings screen.
 *
 * The password is **never** part of this state: it is not stored, not
 * displayed and not written to disk. The router address is not a setting: it
 * is detected from the current Wi-Fi network.
 */
class SettingsViewModel(
    private val repository: RouterRepository,
    private val settingsStore: SettingsStorage
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsStore.username.collect { username ->
                _state.update { it.copy(username = username) }
            }
        }
        viewModelScope.launch {
            settingsStore.themeMode.collect { mode ->
                _state.update { it.copy(themeMode = mode) }
            }
        }
    }

    fun onUsernameChanged(username: String) {
        _state.update { it.copy(username = username, savedConfirmation = false) }
    }

    fun onThemeModeChanged(mode: ThemeMode) {
        _state.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            settingsStore.saveThemeMode(mode)
        }
    }

    /** Saves the administrator name. */
    fun save() {
        if (_state.value.isSaving) return
        _state.update { it.copy(isSaving = true, savedConfirmation = false) }
        viewModelScope.launch {
            settingsStore.saveUsername(_state.value.username)
            _state.update { it.copy(isSaving = false, savedConfirmation = true) }
        }
    }

    /** Drops the session and returns to the login screen. */
    fun disconnect(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.disconnect()
            onDone()
        }
    }
}
