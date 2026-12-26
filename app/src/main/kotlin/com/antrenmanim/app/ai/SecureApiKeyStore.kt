package com.antrenmanim.app.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Kullanıcının kendi Gemini API anahtarını cihaz Keystore / EncryptedSharedPreferences
 * ile şifreli olarak saklar. Anahtar hiçbir zaman koda gömülmez veya loglanmaz.
 */
class SecureApiKeyStore(context: Context) {

    private val prefs: SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrNull()

    fun getApiKey(): String? = prefs?.getString(KEY_GEMINI_API, null)?.takeIf { it.isNotBlank() }

    fun hasApiKey(): Boolean = getApiKey() != null

    fun saveApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            clearApiKey()
            return
        }
        prefs?.edit()?.putString(KEY_GEMINI_API, cleaned)?.apply()
    }

    fun clearApiKey() {
        prefs?.edit()?.remove(KEY_GEMINI_API)?.apply()
    }

    fun maskedKeyPreview(): String {
        val key = getApiKey() ?: return ""
        if (key.length <= 8) return "••••••••"
        return "${key.take(4)}••••${key.takeLast(4)}"
    }

    companion object {
        private const val PREFS_FILE = "antrenmanim_secure_keys"
        private const val KEY_GEMINI_API = "gemini_api_key"
    }
}
