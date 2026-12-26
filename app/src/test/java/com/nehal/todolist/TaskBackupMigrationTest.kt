package com.nehal.todolist

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TaskBackupMigrationTest {

    @Test
    fun versionOneTaskDatabaseMigratesWithoutLosingRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "backup-migration-test.db"
        context.deleteDatabase(databaseName)

        val legacyFile = context.getDatabasePath(databaseName)
        legacyFile.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(legacyFile, null)
        legacy.execSQL(
            """
            CREATE TABLE `tasks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `isDone` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `completedAt` INTEGER
            )
            """.trimIndent(),
        )
        legacy.execSQL(
            "INSERT INTO `tasks` (`id`, `title`, `isDone`, `createdAt`, `completedAt`) " +
                "VALUES (5, 'Existing task', 0, 1700000000000, NULL)",
        )
        legacy.version = 1
        legacy.close()

        val database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(listOf("Existing task"), database.taskDao().allTasks().map { it.title })
            val importedTable = database.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='imported_task_origins'",
            )
            importedTable.use { assertTrue(it.moveToFirst()) }
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }
}
