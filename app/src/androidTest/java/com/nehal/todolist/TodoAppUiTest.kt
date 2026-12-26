package com.nehal.todolist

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
}
