package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.PlayerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "strikezone_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AIM_SENSITIVITY = floatPreferencesKey("aim_sensitivity")
        val SHOW_FPS = booleanPreferencesKey("show_fps")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val AUTO_SPRINT = booleanPreferencesKey("auto_sprint")
        val BEST_3D_SCORE = intPreferencesKey("best_3d_score")
        val BEST_TOPDOWN_SCORE = intPreferencesKey("best_topdown_score")
    }

    val settingsFlow: Flow<PlayerSettings> = context.settingsDataStore.data.map { prefs ->
        PlayerSettings(
            aimSensitivity = prefs[Keys.AIM_SENSITIVITY] ?: 1.0f,
            showFps = prefs[Keys.SHOW_FPS] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            autoSprint = prefs[Keys.AUTO_SPRINT] ?: true,
            best3dScore = prefs[Keys.BEST_3D_SCORE] ?: 0,
            bestTopDownScore = prefs[Keys.BEST_TOPDOWN_SCORE] ?: 0
        )
    }

    suspend fun updateSensitivity(value: Float) {
        context.settingsDataStore.edit { it[Keys.AIM_SENSITIVITY] = value.coerceIn(0.4f, 2.5f) }
    }

    suspend fun updateShowFps(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_FPS] = enabled }
    }

    suspend fun updateSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun updateAutoSprint(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SPRINT] = enabled }
    }

    suspend fun record3dScore(score: Int) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.BEST_3D_SCORE] ?: 0
            if (score > current) prefs[Keys.BEST_3D_SCORE] = score
        }
    }

    suspend fun recordTopDownScore(score: Int) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.BEST_TOPDOWN_SCORE] ?: 0
            if (score > current) prefs[Keys.BEST_TOPDOWN_SCORE] = score
        }
    }
}
