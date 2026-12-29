package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.security.UrlSecurity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yanDataStore: DataStore<Preferences> by preferencesDataStore(name = "yanhh3d_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BASE_DOMAIN = stringPreferencesKey("base_domain")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
        val DESKTOP_UA = booleanPreferencesKey("desktop_user_agent")
        val AUTO_HISTORY = booleanPreferencesKey("auto_save_history")
    }

    val settingsFlow: Flow<AppSettings> = context.yanDataStore.data.map { prefs ->
        val rawDomain = prefs[Keys.BASE_DOMAIN] ?: AppSettings.DEFAULT_DOMAIN
        AppSettings(
            baseDomain = UrlSecurity.normalizeDomain(rawDomain) ?: AppSettings.DEFAULT_DOMAIN,
            blockPopups = prefs[Keys.BLOCK_POPUPS] ?: true,
            desktopUserAgent = prefs[Keys.DESKTOP_UA] ?: false,
            autoSaveHistory = prefs[Keys.AUTO_HISTORY] ?: true,
        )
    }

    suspend fun updateDomain(rawDomain: String): Boolean {
        val safeDomain = UrlSecurity.normalizeDomain(rawDomain) ?: return false
        context.yanDataStore.edit { it[Keys.BASE_DOMAIN] = safeDomain }
        return true
    }

    suspend fun resetDomain() {
        context.yanDataStore.edit { it[Keys.BASE_DOMAIN] = AppSettings.DEFAULT_DOMAIN }
    }

    suspend fun setBlockPopups(enabled: Boolean) {
        context.yanDataStore.edit { it[Keys.BLOCK_POPUPS] = enabled }
    }

    suspend fun setDesktopUserAgent(enabled: Boolean) {
        context.yanDataStore.edit { it[Keys.DESKTOP_UA] = enabled }
    }

    suspend fun setAutoSaveHistory(enabled: Boolean) {
        context.yanDataStore.edit { it[Keys.AUTO_HISTORY] = enabled }
    }
}
