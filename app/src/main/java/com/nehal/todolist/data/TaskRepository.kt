package com.nehal.todolist.data

import android.content.Context
import android.util.Log
import com.nehal.todolist.widget.TodoWidgetProvider
import kotlinx.coroutines.flow.Flow

/**
 * The one place that changes tasks. Every change calls [refreshWidgetSafely], which refreshes
 * the home screen widget without turning a successful database write into a reported save failure.
 */
class TaskRepository(
    private val dao: TaskDao,
    private val onChanged: () -> Unit = {},
) {

    val activeTasks: Flow<List<Task>> = dao.observeActive()
    val completedTasks: Flow<List<Task>> = dao.observeCompleted()

    suspend fun add(title: String): Long {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "A task needs a title" }
        val id = dao.insert(Task(title = clean))
        refreshWidgetSafely()
        return id
    }

    suspend fun edit(id: Long, title: String) {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "A task needs a title" }
        dao.rename(id, clean)
        refreshWidgetSafely()
    }

    suspend fun complete(id: Long) {
        dao.markDone(id, System.currentTimeMillis())
        refreshWidgetSafely()
    }

    suspend fun restore(id: Long) {
        dao.restore(id)
        refreshWidgetSafely()
    }

    /** Ticks a pending task, or unticks a completed one. */
    suspend fun toggle(id: Long) {
        val task = dao.getById(id) ?: return
        if (task.isDone) restore(id) else complete(id)
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
        refreshWidgetSafely()
    }

    suspend fun clearCompleted() {
        dao.clearCompleted()
        refreshWidgetSafely()
    }

    suspend fun activeTasksNow(): List<Task> = dao.activeTasks()

    suspend fun backupSnapshot(): List<Task> = dao.allTasks()

    suspend fun importBackup(
        backup: TaskBackup,
        localInstallationId: String,
        replaceExisting: Boolean,
    ) {
        require(backup.sourceInstallationId.isNotBlank()) { "Backup source is missing" }
        dao.importBackup(
            tasks = backup.tasks,
            sourceInstallationId = backup.sourceInstallationId,
            localInstallationId = localInstallationId,
            replaceExisting = replaceExisting,
        )
        refreshWidgetSafely()
    }

    private fun refreshWidgetSafely() {
        try {
            onChanged()
        } catch (exception: Exception) {
            // The Room write has already succeeded. A widget rendering problem must not
            // make the UI report that the task itself failed to save.
            Log.w(TAG, "Task data changed, but the home screen widget could not refresh", exception)
        }
    }

    companion object {
        private const val TAG = "TaskRepository"

        @Volatile
        private var instance: TaskRepository? = null

        fun get(context: Context): TaskRepository {
            val app = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: TaskRepository(
                    dao = AppDatabase.get(app).taskDao(),
                    onChanged = { TodoWidgetProvider.updateAll(app) },
                ).also { instance = it }
            }
        }
    }
}
