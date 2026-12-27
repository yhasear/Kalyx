package com.kalyx.app.data.local

import android.content.Context
import androidx.core.content.edit
import com.kalyx.app.util.PinHashHelper

enum class PinResult {
    PRIMARY,
    DECOY,
    INVALID
}

class PrivacyPrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("kalyx_privacy_prefs", Context.MODE_PRIVATE)

    var blockScreenshots: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, true)
        set(value) = prefs.edit { putBoolean(KEY_BLOCK_SCREENSHOTS, value) }

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(value) = prefs.edit { putBoolean(KEY_APP_LOCK, value) }

    val hasPrimaryPin: Boolean
        get() = !prefs.getString(KEY_PRIMARY_PIN_HASH, null).isNullOrBlank()

    val hasDecoyPin: Boolean
        get() = !prefs.getString(KEY_DECOY_PIN_HASH, null).isNullOrBlank()

    fun setPrimaryPin(pin: String) {
        if (pin.isBlank()) {
            prefs.edit {
                remove(KEY_PRIMARY_PIN_SALT)
                remove(KEY_PRIMARY_PIN_HASH)
            }
            return
        }
        val salt = PinHashHelper.generateSalt()
        val hash = PinHashHelper.hashPin(pin, salt)
        prefs.edit {
            putString(KEY_PRIMARY_PIN_SALT, salt)
            putString(KEY_PRIMARY_PIN_HASH, hash)
        }
    }

    fun setDecoyPin(pin: String) {
        if (pin.isBlank()) {
            prefs.edit {
                remove(KEY_DECOY_PIN_SALT)
                remove(KEY_DECOY_PIN_HASH)
            }
            return
        }
        val salt = PinHashHelper.generateSalt()
        val hash = PinHashHelper.hashPin(pin, salt)
        prefs.edit {
            putString(KEY_DECOY_PIN_SALT, salt)
            putString(KEY_DECOY_PIN_HASH, hash)
        }
    }

    fun verifyPin(pin: String): PinResult {
        val primarySalt = prefs.getString(KEY_PRIMARY_PIN_SALT, "").orEmpty()
        val primaryHash = prefs.getString(KEY_PRIMARY_PIN_HASH, "").orEmpty()
        if (PinHashHelper.matches(pin, primarySalt, primaryHash)) {
            return PinResult.PRIMARY
        }

        val decoySalt = prefs.getString(KEY_DECOY_PIN_SALT, "").orEmpty()
        val decoyHash = prefs.getString(KEY_DECOY_PIN_HASH, "").orEmpty()
        if (PinHashHelper.matches(pin, decoySalt, decoyHash)) {
            return PinResult.DECOY
        }

        return PinResult.INVALID
    }

    companion object {
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_PRIMARY_PIN_SALT = "primary_pin_salt"
        private const val KEY_PRIMARY_PIN_HASH = "primary_pin_hash"
        private const val KEY_DECOY_PIN_SALT = "decoy_pin_salt"
        private const val KEY_DECOY_PIN_HASH = "decoy_pin_hash"
    }
}
