package com.example.security

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

class AuthManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("xauusd_security_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_ENABLED = "pin_enabled"
        private const val KEY_IS_AUTHENTICATED = "is_authenticated"
        private const val DEFAULT_PIN = "1234"
    }

    init {
        // Initialize default PIN hash if not set
        if (!prefs.contains(KEY_PIN_HASH)) {
            setPin(DEFAULT_PIN)
            prefs.edit().putBoolean(KEY_PIN_ENABLED, false).apply()
        }
    }

    fun isPinEnabled(): Boolean {
        return prefs.getBoolean(KEY_PIN_ENABLED, false)
    }

    fun setPinEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PIN_ENABLED, enabled).apply()
    }

    fun isAuthenticated(): Boolean {
        if (!isPinEnabled()) return true
        return prefs.getBoolean(KEY_IS_AUTHENTICATED, false)
    }

    fun setAuthenticated(authenticated: Boolean) {
        prefs.edit().putBoolean(KEY_IS_AUTHENTICATED, authenticated).apply()
    }

    fun verifyPin(enteredPin: String): Boolean {
        val storedHash = prefs.getString(KEY_PIN_HASH, "") ?: ""
        val enteredHash = hashPin(enteredPin)
        val success = storedHash == enteredHash
        if (success) {
            setAuthenticated(true)
        }
        return success
    }

    fun setPin(newPin: String) {
        val hash = hashPin(newPin)
        prefs.edit().putString(KEY_PIN_HASH, hash).apply()
    }

    private fun hashPin(pin: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(pin.toByteArray(Charsets.UTF_8))
            hashBytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            pin
        }
    }
}
