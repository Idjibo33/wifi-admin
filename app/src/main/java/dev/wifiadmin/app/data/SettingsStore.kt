package dev.wifiadmin.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "wifi_admin_settings")

/** User-selectable appearance mode. */
enum class ThemeMode(val label: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre"),
}

/**
 * The settings that survive a restart.
 *
 * Only non-secret preferences (administrator name and appearance mode) are
 * stored. **The administrator password is deliberately not stored**: it is
 * kept in memory for the duration of the session only.
 */
interface SettingsStorage {
    val username: Flow<String>
    suspend fun saveUsername(username: String)
    val themeMode: Flow<ThemeMode> get() = flowOf(ThemeMode.SYSTEM)
    suspend fun saveThemeMode(mode: ThemeMode) {}
}

class SettingsStore(private val context: Context) : SettingsStorage {

    private object Keys {
        val USERNAME = stringPreferencesKey("router_username")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
    }

    override val username: Flow<String> = context.dataStore.data.map { it[Keys.USERNAME] ?: DEFAULT_USERNAME }

    override val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM
    }

    override suspend fun saveUsername(username: String) {
        context.dataStore.edit { it[Keys.USERNAME] = username.trim() }
    }

    override suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    companion object {
        const val DEFAULT_USERNAME = "admin"
    }
}
