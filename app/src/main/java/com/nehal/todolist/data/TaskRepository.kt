package com.nehal.todolist.data

import android.content.Context
import com.nehal.todolist.widget.TodoWidgetProvider
import kotlinx.coroutines.flow.Flow

/**
 * The one place that changes tasks. Every change calls [onChanged], which refreshes
 * the home screen widget straight away.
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
        onChanged()
        return id
    }

    suspend fun edit(id: Long, title: String) {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "A task needs a title" }
        dao.rename(id, clean)
        onChanged()
    }

    suspend fun complete(id: Long) {
        dao.markDone(id, System.currentTimeMillis())
        onChanged()
    }

    suspend fun restore(id: Long) {
        dao.restore(id)
        onChanged()
    }

    /** Ticks a pending task, or unticks a completed one. */
    suspend fun toggle(id: Long) {
        val task = dao.getById(id) ?: return
        if (task.isDone) restore(id) else complete(id)
    }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
        onChanged()
    }

    suspend fun clearCompleted() {
        dao.clearCompleted()
        onChanged()
    }

    suspend fun activeTasksNow(): List<Task> = dao.activeTasks()

    companion object {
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
