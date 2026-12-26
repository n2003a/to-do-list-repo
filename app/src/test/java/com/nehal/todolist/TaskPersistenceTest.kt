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

        var openDatabase: AppDatabase? = null
        try {
            val firstDatabase = Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()
            openDatabase = firstDatabase
            var repository = TaskRepository(firstDatabase.taskDao())

            val pendingId = repository.add("Survive a restart")
            val completedId = repository.add("বাংলা، اردو، हिन्दी، ✅")
            repository.complete(completedId)
            repository.edit(pendingId, "Edited before restart")
            firstDatabase.close()
            openDatabase = null

            val reopenedDatabase = Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()
            openDatabase = reopenedDatabase
            repository = TaskRepository(reopenedDatabase.taskDao())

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
            openDatabase?.close()
            context.deleteDatabase(databaseName)
        }
    }
}
