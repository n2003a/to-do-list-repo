package com.nehal.todolist

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.data.Task
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TaskBackupMigrationTest {

    @Test
    fun backupIdentityMigrationDoesNotDeleteExistingTaskRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "backup-migration-test.db"
        context.deleteDatabase(databaseName)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            database.taskDao().insert(Task(id = 5, title = "Existing task", createdAt = 1_700_000_000_000L))

            // Execute the 1 -> 2 migration DDL against an already populated Room database.
            // CREATE IF NOT EXISTS is intentional: migration is safe to rerun during validation.
            AppDatabase.MIGRATION_1_2.migrate(database.openHelper.writableDatabase)

            assertEquals(
                listOf("Existing task"),
                database.taskDao().allTasks().map { it.title },
            )
            val table = database.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='imported_task_origins'",
            )
            table.use { assertEquals(true, it.moveToFirst()) }
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }
}
