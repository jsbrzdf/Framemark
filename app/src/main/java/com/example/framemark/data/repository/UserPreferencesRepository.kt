package com.example.framemark.data.repository

import android.content.Context

data class SignaturePreferences(
    val signature: String = "",
    val showSignature: Boolean = true,
)

class UserPreferencesRepository(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSignature(): SignaturePreferences {
        return SignaturePreferences(
            signature = prefs.getString(KEY_SIGNATURE, "").orEmpty(),
            showSignature = prefs.getBoolean(KEY_SHOW_SIGNATURE, true),
        )
    }

    fun saveSignature(signature: String, showSignature: Boolean) {
        prefs.edit()
            .putString(KEY_SIGNATURE, signature)
            .putBoolean(KEY_SHOW_SIGNATURE, showSignature)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "framemark_prefs"
        const val KEY_SIGNATURE = "custom_signature"
        const val KEY_SHOW_SIGNATURE = "show_signature"
    }
}
