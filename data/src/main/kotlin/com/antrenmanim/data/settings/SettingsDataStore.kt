package com.antrenmanim.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "antrenmanim_settings")

@Serializable
data class AppSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val defaultRestSeconds: Int = 90,
    val reduceMotion: Boolean = false,
    val shaderEnabled: Boolean = true,
    // Bulut Gemini AI (varsayılan KAPALI, ilk kullanımda açık onay gerektirir)
    val cloudAiEnabled: Boolean = false,
    val cloudAiConsentAccepted: Boolean = false,
    // İsteğe bağlı yerel Wi-Fi MinerU FastAPI sunucusu (varsayılan KAPALI)
    val mineruServerEnabled: Boolean = false,
    val mineruServerUrl: String = ""
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_enabled")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val TTS = booleanPreferencesKey("tts_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val DEFAULT_REST = intPreferencesKey("default_rest_seconds")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val SHADER_ENABLED = booleanPreferencesKey("shader_enabled")
        val CLOUD_AI_ENABLED = booleanPreferencesKey("cloud_ai_enabled")
        val CLOUD_AI_CONSENT = booleanPreferencesKey("cloud_ai_consent_accepted")
        val MINERU_SERVER_ENABLED = booleanPreferencesKey("mineru_server_enabled")
        val MINERU_SERVER_URL = stringPreferencesKey("mineru_server_url")
        val SELECTED_DAY_ID = longPreferencesKey("selected_day_id")
    }

    val selectedDayIdFlow: Flow<Long?> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_DAY_ID]?.takeIf { it > 0L }
    }

    suspend fun setSelectedDayId(dayId: Long?) {
        context.settingsDataStore.edit { prefs ->
            if (dayId == null || dayId <= 0L) {
                prefs.remove(Keys.SELECTED_DAY_ID)
            } else {
                prefs[Keys.SELECTED_DAY_ID] = dayId
            }
        }
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            soundEnabled = prefs[Keys.SOUND] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            ttsEnabled = prefs[Keys.TTS] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            defaultRestSeconds = (prefs[Keys.DEFAULT_REST] ?: 90).coerceIn(15, 300),
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            shaderEnabled = prefs[Keys.SHADER_ENABLED] ?: true,
            cloudAiEnabled = prefs[Keys.CLOUD_AI_ENABLED] ?: false,
            cloudAiConsentAccepted = prefs[Keys.CLOUD_AI_CONSENT] ?: false,
            mineruServerEnabled = prefs[Keys.MINERU_SERVER_ENABLED] ?: false,
            mineruServerUrl = prefs[Keys.MINERU_SERVER_URL] ?: ""
        )
    }

    suspend fun update(settings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SOUND] = settings.soundEnabled
            prefs[Keys.VIBRATION] = settings.vibrationEnabled
            prefs[Keys.TTS] = settings.ttsEnabled
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.DEFAULT_REST] = settings.defaultRestSeconds.coerceIn(15, 300)
            prefs[Keys.REDUCE_MOTION] = settings.reduceMotion
            prefs[Keys.SHADER_ENABLED] = settings.shaderEnabled
            prefs[Keys.CLOUD_AI_ENABLED] = settings.cloudAiEnabled
            prefs[Keys.CLOUD_AI_CONSENT] = settings.cloudAiConsentAccepted
            prefs[Keys.MINERU_SERVER_ENABLED] = settings.mineruServerEnabled
            prefs[Keys.MINERU_SERVER_URL] = settings.mineruServerUrl.trim()
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) = context.settingsDataStore.edit { it[Keys.SOUND] = enabled }
    suspend fun setVibrationEnabled(enabled: Boolean) = context.settingsDataStore.edit { it[Keys.VIBRATION] = enabled }
    suspend fun setTtsEnabled(enabled: Boolean) = context.settingsDataStore.edit { it[Keys.TTS] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = context.settingsDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    suspend fun setDefaultRestSeconds(seconds: Int) = context.settingsDataStore.edit { it[Keys.DEFAULT_REST] = seconds.coerceIn(15, 300) }
    suspend fun setReduceMotion(enabled: Boolean) = context.settingsDataStore.edit { it[Keys.REDUCE_MOTION] = enabled }
    suspend fun setShaderEnabled(enabled: Boolean) = context.settingsDataStore.edit { it[Keys.SHADER_ENABLED] = enabled }
}
