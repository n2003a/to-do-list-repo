package com.nehal.todolist

import android.Manifest
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.i18n.AppLanguage
import com.nehal.todolist.settings.SettingsStore
import com.nehal.todolist.widget.TodoWidgetActionReceiver
import com.nehal.todolist.widget.TodoWidgetProvider
import com.nehal.todolist.widget.TodoWidgetService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TodoAppUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearStoredTasks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AppDatabase.get(context).clearAllTables()
        composeRule.waitForIdle()

        // Settings persist between emulator runs. Normalize the language before assertions.
        if (SettingsStore(context).language == AppLanguage.URDU) {
            composeRule.onNodeWithTag("switch-language").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun encryptedBackupExportPromptsForPasswordAndRejectsShortPasswords() {
        composeRule.onNodeWithContentDescription("Theme").performClick()
        composeRule.onNodeWithText("Export encrypted backup").performClick()
        composeRule.onNodeWithText("Protect your backup").assertIsDisplayed()

        composeRule.onNodeWithTag("backup-password").performTextInput("short")
        composeRule.onNodeWithTag("backup-password-confirm").performTextInput("short")
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Use a password with at least 12 characters.").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
    }

    @Test
    fun clearCompletedRequiresConfirmation() {
        composeRule.onNodeWithTag("add-task").performClick()
        composeRule.onNodeWithText("What needs doing?").performTextInput("Finish report")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithContentDescription("Mark as done").performClick()

        composeRule.onNodeWithText("Clear completed").performClick()
        composeRule.onNodeWithText("Delete all completed tasks? This cannot be undone.").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Finish report").assertIsDisplayed()

        composeRule.onNodeWithText("Clear completed").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("No completed tasks yet.").assertIsDisplayed()
    }

    @Test
    fun taskFlowSupportsCrudUrduThemeAndActivityRecreation() {
        composeRule.onNodeWithText("No pending tasks. Tap + to add one.").assertIsDisplayed()

        composeRule.onNodeWithTag("add-task").performClick()
        composeRule.onNodeWithText("What needs doing?").assertExists()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithTag("add-task").performClick()
        composeRule.onNodeWithText("What needs doing?").performTextInput("Buy milk")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Buy milk").assertIsDisplayed()

        composeRule.onNodeWithText("Buy milk").performClick()
        composeRule.onNode(hasSetTextAction()).performTextClearance()
        composeRule.onNode(hasSetTextAction()).performTextInput("Buy oat milk")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Buy oat milk").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Mark as done").performClick()
        composeRule.onNodeWithText("No pending tasks. Tap + to add one.").assertIsDisplayed()
        composeRule.onNodeWithText("Buy oat milk").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Delete").performClick()
        composeRule.onNodeWithText("Delete this task? This cannot be undone.").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Buy oat milk").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Restore").performClick()
        composeRule.onNodeWithText("Buy oat milk").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete").performClick()
        composeRule.onNodeWithText("Delete this task? This cannot be undone.").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Buy oat milk").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete").performClick()
        composeRule.onNodeWithText("Delete this task? This cannot be undone.").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("No pending tasks. Tap + to add one.").assertIsDisplayed()

        // Exercise the Urdu UI and persist a right-to-left task title.
        composeRule.onNodeWithText("اردو").performClick()
        composeRule.onNodeWithTag("add-task").performClick()
        composeRule.onNodeWithText("کیا کرنا ہے؟").performTextInput("مکتب، ۲۰۲۶، ✅")
        composeRule.onNodeWithText("محفوظ کریں").performClick()
        composeRule.onNodeWithText("مکتب، ۲۰۲۶، ✅").assertIsDisplayed()

        // Check the theme selector without losing the task.
        composeRule.onNodeWithContentDescription("تھیم").performClick()
        composeRule.onNodeWithText("گہرا").performClick()
        composeRule.onNodeWithText("مکتب، ۲۰۲۶، ✅").assertIsDisplayed()

        // The saved language and Room data should still be available after Activity recreation.
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مکتب، ۲۰۲۶، ✅").assertIsDisplayed()
        composeRule.onNodeWithText("English").assertIsDisplayed()
    }
    @Test
    fun mergedManifestKeepsTaskDataLocalAndComponentsPrivate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packageManager = context.packageManager
        val packageInfo = packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_ACTIVITIES or
                PackageManager.GET_PERMISSIONS or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_SERVICES,
        )

        assertFalse(
            "The app must not request network access",
            packageInfo.requestedPermissions.orEmpty().contains(Manifest.permission.INTERNET),
        )

        val applicationInfo = packageManager.getApplicationInfo(context.packageName, 0)
        assertFalse(
            "Android backup must remain disabled for local-only tasks",
            applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
        )

        val exportedActivities = packageInfo.activities.orEmpty()
            .filter { it.exported }
            .map { it.name }
            .toSet()
        assertEquals(
            "Only the launcher activity should be exported",
            setOf(MainActivity::class.java.name),
            exportedActivities,
        )
        assertFalse(
            "The unused Compose test activity must not be merged into the app manifest",
            packageInfo.activities.orEmpty().any { it.name == "androidx.activity.ComponentActivity" },
        )

        val quickAdd = packageManager.getActivityInfo(
            ComponentName(context, QuickAddActivity::class.java),
            0,
        )
        assertFalse("Quick Add must remain private", quickAdd.exported)

        val widgetProvider = packageManager.getReceiverInfo(
            ComponentName(context, TodoWidgetProvider::class.java),
            0,
        )
        assertTrue("Android must be able to send widget updates", widgetProvider.exported)

        val taskActionReceiver = packageManager.getReceiverInfo(
            ComponentName(context, TodoWidgetActionReceiver::class.java),
            0,
        )
        assertFalse("Task-changing widget broadcasts must remain private", taskActionReceiver.exported)

        val widgetService = packageManager.getServiceInfo(
            ComponentName(context, TodoWidgetService::class.java),
            0,
        )
        assertTrue(widgetService.exported)
        assertEquals("android.permission.BIND_REMOTEVIEWS", widgetService.permission)
    }

}
