package com.jayconnelly.teetime.data

import android.content.Context

data class PhoneSettings(
    val baseUrl: String = "",
    val apiToken: String = "",
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("tee-time-settings", Context.MODE_PRIVATE)

    fun load(): PhoneSettings = PhoneSettings(
        baseUrl = prefs.getString(KEY_URL, "") ?: "",
        apiToken = prefs.getString(KEY_TOKEN, "") ?: "",
    )

    fun save(settings: PhoneSettings) {
        prefs.edit()
            .putString(KEY_URL, settings.baseUrl.trim())
            .putString(KEY_TOKEN, settings.apiToken.trim())
            .apply()
    }

    private companion object {
        const val KEY_URL = "base_url"
        const val KEY_TOKEN = "api_token"
    }
}
