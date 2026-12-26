package com.nehal.todolist

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.i18n.AppLanguage
import com.nehal.todolist.settings.SettingsStore
import com.nehal.todolist.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsStoreTest {

    @Test
    fun languageAndThemeSurviveCreatingANewSettingsStore() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()

        try {
            val settings = SettingsStore(context)
            settings.updateLanguage(AppLanguage.URDU)
            settings.updateTheme(ThemeMode.DARK)

            val reopenedSettings = SettingsStore(context)
            assertEquals(AppLanguage.URDU, reopenedSettings.language)
            assertEquals(ThemeMode.DARK, reopenedSettings.theme)
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun installationIdentityPersistsAcrossSettingsStoreInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()

        try {
            val first = SettingsStore(context).installationId
            val second = SettingsStore(context).installationId
            assertEquals(first, second)
            assertEquals(36, first.length)
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun missingOrUnknownStoredValuesUseSafeDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        preferences.edit()
            .putString("language", "unsupported")
            .putString("theme", "unsupported")
            .commit()

        try {
            val settings = SettingsStore(context)
            assertEquals(AppLanguage.ENGLISH, settings.language)
            assertEquals(ThemeMode.SYSTEM, settings.theme)
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
