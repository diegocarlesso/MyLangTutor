package com.example.mylangtutor

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureStore(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveBaseUrl(url: String) {
        prefs.edit().putString(KEY_BASE_URL, url.trim()).apply()
    }

    fun getBaseUrl(): String = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL

    fun saveAppToken(token: String) {
        prefs.edit().putString(KEY_APP_TOKEN, token.trim()).apply()
    }

    fun getAppToken(): String = prefs.getString(KEY_APP_TOKEN, "") ?: ""

    companion object {
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_APP_TOKEN = "app_token"
        private const val DEFAULT_BASE_URL = "https://lingua-proxy.vercel.app"
    }
}