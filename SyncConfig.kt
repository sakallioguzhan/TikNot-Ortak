package com.personal.tiknotortak.data

import android.content.Context

data class SyncConfig(
    val supabaseUrl: String,
    val anonKey: String,
    val roomCode: String,
    val myRole: String, // "A" or "B"
    val pwaUrl: String
) {
    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && anonKey.isNotBlank() && roomCode.isNotBlank()

    val partnerRole: String
        get() = if (myRole == "A") "B" else "A"
}

object SyncPrefs {
    private const val PREF_NAME = "tiknot_ortak_prefs"

    fun load(context: Context): SyncConfig {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return SyncConfig(
            supabaseUrl = prefs.getString("url", "") ?: "",
            anonKey = prefs.getString("key", "") ?: "",
            roomCode = prefs.getString("room", "") ?: "",
            myRole = prefs.getString("role", "A") ?: "A",
            pwaUrl = prefs.getString("pwa_url", "") ?: ""
        )
    }

    fun save(context: Context, config: SyncConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString("url", config.supabaseUrl.trim().trimEnd('/'))
            .putString("key", config.anonKey.trim())
            .putString("room", config.roomCode.trim())
            .putString("role", if (config.myRole == "B") "B" else "A")
            .putString("pwa_url", config.pwaUrl.trim())
            .apply()
    }
}
