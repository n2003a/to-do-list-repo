package com.nehal.todolist.widget

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.nehal.todolist.R
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.data.Task
import com.nehal.todolist.i18n.AppLanguage
import com.nehal.todolist.i18n.Strings
import com.nehal.todolist.settings.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** Fills the widget's scrollable list with all tasks; completed ones are struck through. */
class TodoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = TodoWidgetFactory(applicationContext)
}

class TodoWidgetFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var tasks: List<Task> = emptyList()
    private var language: AppLanguage = AppLanguage.ENGLISH
    private var dark: Boolean = false

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        tasks = try {
            runBlocking(Dispatchers.IO) { AppDatabase.get(context).taskDao().allTasks() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            Log.e(TAG, "Could not load tasks for the home screen widget", exception)
            emptyList()
        }
        language = SettingsStore(context).language
        dark = TodoWidgetProvider.isDarkTheme(context)
    }

    override fun onDestroy() {
        tasks = emptyList()
    }

    override fun getCount(): Int = tasks.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_todo_item)
        val task = tasks.getOrNull(position) ?: return views
        val strings = Strings.of(language)

        views.setTextViewText(R.id.item_title, task.title)
        views.setTextColor(R.id.item_title, if (dark) COLOR_TEXT_DARK else COLOR_TEXT_LIGHT)
        // Rows are reused, so the flags are set for pending tasks too.
        val strike = if (task.isDone) Paint.STRIKE_THRU_TEXT_FLAG else 0
        views.setInt(R.id.item_title, "setPaintFlags", Paint.ANTI_ALIAS_FLAG or strike)
        views.setImageViewResource(
            R.id.item_circle,
            when {
                task.isDone && dark -> R.drawable.ic_circle_done_dark
                task.isDone -> R.drawable.ic_circle_done
                dark -> R.drawable.ic_circle_dark
                else -> R.drawable.ic_circle
            },
        )
        views.setContentDescription(R.id.item_circle, if (task.isDone) strings.restore else strings.complete)
        views.setInt(
            R.id.item_root,
            "setLayoutDirection",
            if (language.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR,
        )

        // Tapping the circle (or the row) ticks or unticks the task; tapping the title opens the app.
        val tick = Intent().putExtra(TodoWidgetProvider.EXTRA_TASK_ID, task.id)
        views.setOnClickFillInIntent(R.id.item_root, tick)
        views.setOnClickFillInIntent(R.id.item_circle, tick)
        views.setOnClickFillInIntent(R.id.item_title, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = tasks.getOrNull(position)?.id ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private companion object {
        const val TAG = "TodoWidgetService"
        const val COLOR_TEXT_LIGHT = 0xFF1B1B1B.toInt()
        const val COLOR_TEXT_DARK = 0xFFFFFFFF.toInt()
    }
}
