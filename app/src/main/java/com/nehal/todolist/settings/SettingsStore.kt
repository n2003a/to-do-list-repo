package com.nehal.todolist.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nehal.todolist.i18n.AppLanguage
import java.util.UUID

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

    /** Random stable identity for this installation; used only to merge encrypted backups safely. */
    val installationId: String = getOrCreateInstallationId()

    var language by mutableStateOf(AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null)))
        private set

    var theme by mutableStateOf(ThemeMode.fromId(prefs.getString(KEY_THEME, null)))
        private set

    private fun getOrCreateInstallationId(): String {
        prefs.getString(KEY_INSTALLATION_ID, null)?.let { existing ->
            if (existing.isNotBlank()) return existing
        }
        val generated = UUID.randomUUID().toString()
        check(prefs.edit().putString(KEY_INSTALLATION_ID, generated).commit()) {
            "Could not save this installation's backup identity"
        }
        return generated
    }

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
        private const val KEY_INSTALLATION_ID = "installation_id"
        private const val KEY_THEME = "theme"
    }
}
