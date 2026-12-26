package com.nehal.todolist.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.nehal.todolist.MainActivity
import com.nehal.todolist.QuickAddActivity
import com.nehal.todolist.R
import com.nehal.todolist.data.TaskRepository
import com.nehal.todolist.i18n.Strings
import com.nehal.todolist.settings.SettingsStore
import com.nehal.todolist.settings.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The home screen widget: a scrollable list of tasks, a circle to tick a
 * task off (ticked tasks stay, struck through), and a + button that opens a small window for adding a task.
 */
class TodoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ITEM_CLICK) {
            val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
            if (taskId >= 0) toggleTask(context, taskId) else openApp(context)
        }
        super.onReceive(context, intent)
    }

    private fun toggleTask(context: Context, taskId: Long) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TaskRepository.get(context).toggle(taskId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                Log.e(TAG, "Could not toggle task $taskId from the widget", exception)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun openApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        context.startActivity(intent)
    }

    companion object {
        const val ACTION_ITEM_CLICK = "com.nehal.todolist.action.WIDGET_ITEM_CLICK"
        const val EXTRA_TASK_ID = "com.nehal.todolist.extra.TASK_ID"

        private const val TAG = "TodoWidgetProvider"
        private const val COLOR_TEXT_LIGHT = 0xFF1B1B1B.toInt()
        private const val COLOR_TEXT_DARK = 0xFFFFFFFF.toInt()
        private const val COLOR_MUTED_LIGHT = 0xFF6B6B6B.toInt()
        private const val COLOR_MUTED_DARK = 0xFFA8A8A8.toInt()

        /** Redraws every widget on the home screen. Called after every change. */
        fun updateAll(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, TodoWidgetProvider::class.java))
            ids.forEach { updateWidget(app, manager, it) }
        }

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val app = context.applicationContext
            val settings = SettingsStore(app)
            val language = settings.language
            val strings = Strings.of(language)
            val dark = isDarkTheme(app)

            val views = RemoteViews(app.packageName, R.layout.widget_todo)
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (dark) R.drawable.widget_background_dark else R.drawable.widget_background_light,
            )
            views.setTextViewText(R.id.widget_title, strings.appName)
            views.setTextColor(R.id.widget_title, if (dark) COLOR_TEXT_DARK else COLOR_TEXT_LIGHT)
            views.setTextViewText(R.id.widget_empty, strings.widgetEmpty)
            views.setTextColor(R.id.widget_empty, if (dark) COLOR_MUTED_DARK else COLOR_MUTED_LIGHT)
            views.setContentDescription(R.id.widget_add, strings.widgetAddDescription)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            // RemoteViews has no setLayoutDirection(), so call View's method directly.
            views.setInt(
                R.id.widget_root,
                "setLayoutDirection",
                if (language.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR,
            )

            val adapterIntent = Intent(app, TodoWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list, adapterIntent)

            // One template for the whole list. Each row fills in the task id.
            val clickTemplate = PendingIntent.getBroadcast(
                app,
                widgetId,
                Intent(app, TodoWidgetProvider::class.java).setAction(ACTION_ITEM_CLICK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            views.setPendingIntentTemplate(R.id.widget_list, clickTemplate)

            val addIntent = Intent(app, QuickAddActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(
                R.id.widget_add,
                PendingIntent.getActivity(
                    app,
                    widgetId + 1,
                    addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )

            val openIntent = Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(
                R.id.widget_title,
                PendingIntent.getActivity(
                    app,
                    widgetId + 2,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )

            manager.updateAppWidget(widgetId, views)
            manager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_list)
        }

        fun isDarkTheme(context: Context): Boolean = when (SettingsStore(context).theme) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM ->
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
        }
    }
}
