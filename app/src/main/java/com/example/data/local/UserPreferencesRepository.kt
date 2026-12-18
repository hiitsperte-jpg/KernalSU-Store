package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import com.example.data.model.UiThemeStyle
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ksu_store_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_THEME_STYLE = stringPreferencesKey("ui_theme_style")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh_on_launch")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REQUIRE_HTTPS = booleanPreferencesKey("require_https")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val DOWNLOAD_LOCATION_LABEL = stringPreferencesKey("download_location_label")
        val DEFAULTS_SEEDED = booleanPreferencesKey("default_repos_seeded_v1")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            val mode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.SYSTEM
            val styleName = prefs[Keys.UI_THEME_STYLE] ?: UiThemeStyle.LIQUID_GLASS.name
            val style = UiThemeStyle.entries.firstOrNull { it.name == styleName } ?: UiThemeStyle.LIQUID_GLASS
            UserPreferences(
                themeMode = mode,
                uiThemeStyle = style,
                dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
                autoRefreshOnLaunch = prefs[Keys.AUTO_REFRESH] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                requireHttps = prefs[Keys.REQUIRE_HTTPS] ?: true,
                downloadTreeUri = prefs[Keys.DOWNLOAD_TREE_URI],
                downloadLocationLabel = prefs[Keys.DOWNLOAD_LOCATION_LABEL]
                    ?: "App Downloads (Private + Shareable)"
            )
        }

    suspend fun areDefaultReposSeeded(): Boolean {
        return context.dataStore.data.first()[Keys.DEFAULTS_SEEDED] == true
    }

    suspend fun markDefaultReposSeeded() {
        context.dataStore.edit { it[Keys.DEFAULTS_SEEDED] = true }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUiThemeStyle(style: UiThemeStyle) {
        context.dataStore.edit { it[Keys.UI_THEME_STYLE] = style.name }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setAutoRefreshOnLaunch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REFRESH] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setRequireHttps(required: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_HTTPS] = required }
    }

    suspend fun setDownloadLocation(treeUri: String?, label: String) {
        context.dataStore.edit {
            if (treeUri != null) {
                it[Keys.DOWNLOAD_TREE_URI] = treeUri
            } else {
                it.remove(Keys.DOWNLOAD_TREE_URI)
            }
            it[Keys.DOWNLOAD_LOCATION_LABEL] = label
        }
    }
}
