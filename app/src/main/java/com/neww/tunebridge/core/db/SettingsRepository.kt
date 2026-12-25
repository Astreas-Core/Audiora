package com.neww.tunebridge.core.db

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    companion object {
        const val THEME_OLIVE_NEON = "Olive Neon"
        const val THEME_CLASSIC_BW = "Classic B&W"

        val AUDIO_QUALITY_KEY = stringPreferencesKey("audio_quality")
        val THEME_KEY = stringPreferencesKey("theme")
        val FADE_IN_KEY = intPreferencesKey("fade_in")
        val FADE_OUT_KEY = intPreferencesKey("fade_out")
        val EQ_PRESET_KEY = stringPreferencesKey("eq_preset")
        val EQ_BANDS_KEY = stringPreferencesKey("eq_bands")
    }

    val audioQualityFlow: Flow<String> = context.settingsDataStore.data
        .map { preferences ->
            preferences[AUDIO_QUALITY_KEY] ?: "Auto"
        }

    val themeFlow: Flow<String> = context.settingsDataStore.data
        .map { preferences ->
            when (preferences[THEME_KEY]) {
                THEME_CLASSIC_BW -> THEME_CLASSIC_BW
                else -> THEME_OLIVE_NEON
            }
        }

    val fadeInFlow: Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[FADE_IN_KEY] ?: 0 }

    val fadeOutFlow: Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[FADE_OUT_KEY] ?: 0 }

    val eqPresetFlow: Flow<String> = context.settingsDataStore.data
        .map { preferences ->
            preferences[EQ_PRESET_KEY] ?: "Custom"
        }

    val eqBandsFlow: Flow<String> = context.settingsDataStore.data
        .map { preferences ->
            preferences[EQ_BANDS_KEY] ?: "{}"
        }

    suspend fun setAudioQuality(quality: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[AUDIO_QUALITY_KEY] = quality
        }
    }

    suspend fun setTheme(theme: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[THEME_KEY] = theme
        }
    }

    suspend fun setFadeIn(seconds: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[FADE_IN_KEY] = seconds
        }
    }

    suspend fun setFadeOut(seconds: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[FADE_OUT_KEY] = seconds
        }
    }

    suspend fun setEqPreset(preset: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[EQ_PRESET_KEY] = preset
        }
    }

    suspend fun setEqBands(bandsJson: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[EQ_BANDS_KEY] = bandsJson
        }
    }
}
