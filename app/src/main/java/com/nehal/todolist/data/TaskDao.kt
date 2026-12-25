package com.nehal.todolist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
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
