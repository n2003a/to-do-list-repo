package com.nehal.todolist

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TaskPersistenceTest {

    @Test
    fun tasksSurviveClosingAndReopeningTheDatabase() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "persistence-test.db"
        context.deleteDatabase(databaseName)

        var database: AppDatabase? = null
        try {
            database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()
            var repository = TaskRepository(database.taskDao())

            val pendingId = repository.add("Survive a restart")
            val completedId = repository.add("বাংলা، اردو، हिन्दी، ✅")
            repository.complete(completedId)
            repository.edit(pendingId, "Edited before restart")
            database.close()
            database = null

            database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()
            repository = TaskRepository(database.taskDao())

            assertEquals(
                listOf("Edited before restart"),
                repository.activeTasks.first().map { it.title },
            )
            assertEquals(
                listOf("বাংলা، اردو، हिन्दी، ✅"),
                repository.completedTasks.first().map { it.title },
            )
            assertEquals(completedId, repository.completedTasks.first().single().id)
        } finally {
            database?.close()
            context.deleteDatabase(databaseName)
        }
    }
}
