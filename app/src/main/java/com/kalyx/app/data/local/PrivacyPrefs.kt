package com.kalyx.app.data.local

import android.content.Context
import androidx.core.content.edit

class PrivacyPrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("kalyx_privacy_prefs", Context.MODE_PRIVATE)

    var blockScreenshots: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, true)
        set(value) = prefs.edit { putBoolean(KEY_BLOCK_SCREENSHOTS, value) }

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(value) = prefs.edit { putBoolean(KEY_APP_LOCK, value) }

    companion object {
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_APP_LOCK = "app_lock_enabled"
    }
}
