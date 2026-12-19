package com.ucc.reserveosas.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The menu's Light/Dark switch, like the website's sidebar toggle. Until the user flips it the app
 * follows the phone's setting. Kept on this phone only (not secret, plain preferences).
 */
object ThemePrefs {
    private const val FILE = "ui"
    private const val KEY = "dark_mode"   // absent = follow the phone

    /** null = follow the phone; true/false = the user's choice. */
    var darkMode by mutableStateOf<Boolean?>(null)
        private set

    fun load(context: Context) {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        darkMode = if (p.contains(KEY)) p.getBoolean(KEY, false) else null
    }

    fun set(context: Context, dark: Boolean) {
        darkMode = dark
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, dark).apply()
    }
}
