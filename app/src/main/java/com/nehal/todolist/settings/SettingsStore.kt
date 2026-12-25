package com.nehal.todolist.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nehal.todolist.i18n.AppLanguage

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/** Language and theme, saved in the app's private SharedPreferences on the phone. */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var language by mutableStateOf(AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null)))
        private set

    var theme by mutableStateOf(ThemeMode.fromId(prefs.getString(KEY_THEME, null)))
        private set

    fun updateLanguage(value: AppLanguage) {
        language = value
        prefs.edit().putString(KEY_LANGUAGE, value.tag).apply()
    }

    fun updateTheme(value: ThemeMode) {
        theme = value
        prefs.edit().putString(KEY_THEME, value.id).apply()
    }

    companion object {
        private const val PREFS_NAME = "settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme"
    }
}
