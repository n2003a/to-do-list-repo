package com.nehal.todolist.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nehal.todolist.MainActivity
import com.nehal.todolist.data.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives the widget's private fill-in clicks. This must remain non-exported:
 * an external application must not be able to toggle a user's tasks.
 */
class TodoWidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TodoWidgetProvider.ACTION_ITEM_CLICK) return

        val taskId = intent.getLongExtra(TodoWidgetProvider.EXTRA_TASK_ID, -1L)
        if (taskId >= 0L) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    TaskRepository.get(context).toggle(taskId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    Log.e(TAG, "Could not toggle a task from the widget", exception)
                } finally {
                    pendingResult.finish()
                }
            }
        } else {
            val openIntent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            context.startActivity(openIntent)
        }
    }

    private companion object {
        const val TAG = "TodoWidgetActionReceiver"
    }
}
