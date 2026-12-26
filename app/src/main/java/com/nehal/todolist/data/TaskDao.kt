package com.nehal.todolist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE isDone = 0 ORDER BY createdAt ASC, id ASC")
    fun observeActive(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isDone = 1 ORDER BY completedAt DESC, id DESC")
    fun observeCompleted(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isDone = 0 ORDER BY createdAt ASC, id ASC")
    suspend fun activeTasks(): List<Task>

    /** Every task in the order it was added, so a ticked task keeps its place in the widget. */
    @Query("SELECT * FROM tasks ORDER BY createdAt ASC, id ASC")
    suspend fun allTasks(): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Long): Task?

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun updateTask(task: Task)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query(
        "SELECT * FROM imported_task_origins " +
            "WHERE sourceInstallationId = :sourceId AND sourceTaskId = :sourceTaskId LIMIT 1",
    )
    suspend fun findImportedOrigin(sourceId: String, sourceTaskId: Long): ImportedTaskOrigin?

    @Insert
    suspend fun insertImportedOrigin(origin: ImportedTaskOrigin)

    /**
     * Imports atomically. IDs are local auto-increment values, so foreign installations'
     * task IDs are mapped to local rows instead of being used as global identifiers.
     * Re-importing the same source updates its mapped rows rather than duplicating them.
     */
    @Transaction
    suspend fun importBackup(
        tasks: List<Task>,
        sourceInstallationId: String,
        localInstallationId: String,
        replaceExisting: Boolean,
    ) {
        if (replaceExisting) deleteAllTasks()

        if (sourceInstallationId == localInstallationId) {
            // This is a backup made on this installation. Update existing rows without
            // DELETE/REPLACE semantics, which would cascade-delete foreign-origin mappings.
            tasks.forEach { task ->
                if (getById(task.id) == null) insert(task) else updateTask(task)
            }
            return
        }

        tasks.forEach { importedTask ->
            val existingOrigin = findImportedOrigin(sourceInstallationId, importedTask.id)
            if (existingOrigin != null) {
                updateTask(importedTask.copy(id = existingOrigin.localTaskId))
            } else {
                val localId = insert(importedTask.copy(id = 0))
                insertImportedOrigin(
                    ImportedTaskOrigin(
                        sourceInstallationId = sourceInstallationId,
                        sourceTaskId = importedTask.id,
                        localTaskId = localId,
                    ),
                )
            }
        }
    }

    @Query("UPDATE tasks SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE tasks SET isDone = 1, completedAt = :now WHERE id = :id")
    suspend fun markDone(id: Long, now: Long)

    @Query("UPDATE tasks SET isDone = 0, completedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tasks WHERE isDone = 1")
    suspend fun clearCompleted()
}
