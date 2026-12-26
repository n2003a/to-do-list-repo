package com.nehal.todolist

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.widget.TodoWidgetActionReceiver
import com.nehal.todolist.widget.TodoWidgetProvider
import com.nehal.todolist.widget.TodoWidgetService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WidgetComponentSecurityTest {

    @Test
    fun onlyTheSystemWidgetProviderIsExported() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageManager = context.packageManager

        val widgetProvider = packageManager.getReceiverInfo(
            ComponentName(context, TodoWidgetProvider::class.java),
            PackageManager.GET_META_DATA,
        )
        val actionReceiver = packageManager.getReceiverInfo(
            ComponentName(context, TodoWidgetActionReceiver::class.java),
            PackageManager.GET_META_DATA,
        )
        val widgetService = packageManager.getServiceInfo(
            ComponentName(context, TodoWidgetService::class.java),
            PackageManager.GET_META_DATA,
        )

        assertTrue("Android must be able to send widget update broadcasts", widgetProvider.exported)
        assertFalse("Task-changing widget actions must be private", actionReceiver.exported)
        assertTrue("Only an authorized widget host may bind the adapter service", widgetService.exported)
        assertEquals("android.permission.BIND_REMOTEVIEWS", widgetService.permission)
    }
}
