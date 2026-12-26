package com.nehal.todolist

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.widget.TodoWidgetActionReceiver
import com.nehal.todolist.widget.TodoWidgetProvider
import com.nehal.todolist.QuickAddActivity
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

    @Test
    fun backupAndNetworkAccessRemainDisabledAndQuickAddIsPrivate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageManager = context.packageManager
        val applicationInfo = packageManager.getApplicationInfo(context.packageName, 0)
        val packageInfo = packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val quickAddActivity = packageManager.getActivityInfo(
            ComponentName(context, QuickAddActivity::class.java),
            PackageManager.GET_META_DATA,
        )

        assertFalse(
            "Local-only task data must not be included in Android backup",
            applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
        )
        assertFalse(
            "The application must not request network access",
            packageInfo.requestedPermissions.orEmpty().contains(Manifest.permission.INTERNET),
        )
        assertFalse("The widget Quick Add activity must not be externally launchable", quickAddActivity.exported)
    }
}
