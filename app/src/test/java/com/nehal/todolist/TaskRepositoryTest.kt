package com.nehal.todolist

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.data.TaskRepository
import com.nehal.todolist.data.Task
import com.nehal.todolist.data.TaskBackup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TaskRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: TaskRepository
    private var changeCount = 0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        changeCount = 0
        repository = TaskRepository(database.taskDao()) { changeCount++ }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun addTaskShowsItInPendingList() = runTest {
        repository.add("Buy milk")
        val pending = repository.activeTasks.first()
        assertEquals(1, pending.size)
        assertEquals("Buy milk", pending[0].title)
        assertFalse(pending[0].isDone)
    }

    @Test
    fun emptyAndWhitespaceOnlyTaskTitlesAreRejected() = runTest {
        val invalidTitles = listOf("", " ", "   ", "\n\t  \r")
        invalidTitles.forEach { title ->
            try {
                repository.add(title)
                fail("A blank title should be rejected")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
        assertTrue(repository.activeTasks.first().isEmpty())
        assertEquals(0, changeCount)
    }

    @Test
    fun addTaskTrimsSpacesAndRejectsBlank() = runTest {
        repository.add("   Walk the dog   ")
        assertEquals("Walk the dog", repository.activeTasks.first()[0].title)
        try {
            repository.add("   ")
            fail("A blank title should be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        assertEquals(1, repository.activeTasks.first().size)
    }

    @Test
    fun addTaskPreservesArabicBengaliHindiEmojiAndPunctuation() = runTest {
        val titles = listOf(
            "مراجعة الدرس وحفظ الملاحظات",
            "বাংলা বই পড়া ও নোট লেখা",
            "हिंदी में लेख पढ़ना और नोट बनाना",
            """Review: "quoted" text, O'Reilly, 50%_done; ✅ 📚""",
        )

        titles.forEach { repository.add(it) }

        assertEquals(titles, repository.activeTasks.first().map { it.title })
    }

    @Test
    fun veryLongTaskTitleCanBeAddedAndEdited() = runTest {
        val longTitle = "مرحبا-Task-📚".repeat(2_000)
        val id = repository.add(longTitle)

        assertEquals(longTitle, repository.activeTasks.first().single().title)

        val editedTitle = "বাংলা-" + "x".repeat(20_000)
        repository.edit(id, editedTitle)

        assertEquals(editedTitle, repository.activeTasks.first().single().title)
    }

    @Test
    fun editTrimsSpacesAndRejectsBlankWithoutChangingExistingTitle() = runTest {
        val id = repository.add("Original title")
        repository.edit(id, "  Updated title  ")
        assertEquals("Updated title", repository.activeTasks.first().single().title)

        try {
            repository.edit(id, "  \n ")
            fail("A blank replacement title should be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }

        assertEquals("Updated title", repository.activeTasks.first().single().title)
    }

    @Test
    fun completeMovesTaskToCompleted() = runTest {
        val id = repository.add("Pay bill")
        repository.complete(id)
        assertTrue(repository.activeTasks.first().isEmpty())
        val done = repository.completedTasks.first()
        assertEquals(1, done.size)
        assertTrue(done[0].isDone)
        assertNotNull(done[0].completedAt)
    }

    @Test
    fun editChangesTitleOfPendingAndCompletedTasks() = runTest {
        val id = repository.add("Old title")
        repository.edit(id, "New title")
        assertEquals("New title", repository.activeTasks.first()[0].title)
        repository.complete(id)
        repository.edit(id, "Done title")
        assertEquals("Done title", repository.completedTasks.first()[0].title)
    }

    @Test
    fun deleteRemovesTaskForGood() = runTest {
        val id = repository.add("Throw away")
        repository.delete(id)
        assertTrue(repository.activeTasks.first().isEmpty())
        assertTrue(repository.completedTasks.first().isEmpty())
    }

    @Test
    fun deleteCompletedTaskRemovesItFromCompletedList() = runTest {
        val id = repository.add("Completed then deleted")
        repository.complete(id)
        assertEquals(1, repository.completedTasks.first().size)

        repository.delete(id)

        assertTrue(repository.completedTasks.first().isEmpty())
        assertTrue(repository.activeTasks.first().isEmpty())
    }

    @Test
    fun restorePutsTaskBackInPending() = runTest {
        val id = repository.add("Water plants")
        repository.complete(id)
        repository.restore(id)
        val pending = repository.activeTasks.first()
        assertEquals(1, pending.size)
        assertFalse(pending[0].isDone)
        assertNull(pending[0].completedAt)
        assertTrue(repository.completedTasks.first().isEmpty())
    }

    @Test
    fun unfinishedTasksStayUntilCompleted() = runTest {
        repository.add("One")
        repository.add("Two")
        val first = repository.activeTasks.first().first()
        repository.complete(first.id)
        val pending = repository.activeTasks.first()
        assertEquals(listOf("Two"), pending.map { it.title })
    }

    @Test
    fun clearCompletedOnlyRemovesCompletedTasks() = runTest {
        val a = repository.add("A")
        repository.add("B")
        repository.complete(a)
        repository.clearCompleted()
        assertTrue(repository.completedTasks.first().isEmpty())
        assertEquals(listOf("B"), repository.activeTasks.first().map { it.title })
    }

    @Test
    fun completedTasksAreOrderedNewestFirst() = runTest {
        val firstId = repository.add("First completed")
        val secondId = repository.add("Second completed")
        repository.complete(firstId)
        repository.complete(secondId)

        assertEquals(
            listOf("Second completed", "First completed"),
            repository.completedTasks.first().map { it.title },
        )
    }

    @Test
    fun toggleTicksAndUnticksWithoutLosingTheTask() = runTest {
        val id = repository.add("First")
        repository.add("Second")
        repository.toggle(id)
        val ticked = database.taskDao().allTasks()
        assertEquals(listOf("First", "Second"), ticked.map { it.title })
        assertTrue(ticked[0].isDone)
        repository.toggle(id)
        assertFalse(database.taskDao().allTasks()[0].isDone)
    }

    @Test
    fun togglingUnknownTaskDoesNotRefreshWidget() = runTest {
        repository.toggle(-1L)
        assertEquals(0, changeCount)
        assertTrue(repository.activeTasks.first().isEmpty())
    }

    @Test
    fun everyChangeAsksForAWidgetRefresh() = runTest {
        val id = repository.add("A")
        repository.edit(id, "B")
        repository.complete(id)
        repository.restore(id)
        repository.delete(id)
        assertEquals(5, changeCount)
    }

    @Test
    fun mergingForeignBackupKeepsLocalTasksAndUpdatesPreviouslyImportedRows() = runTest {
        val localId = repository.add("Keep this local task")
        val original = Task(
            id = 1L,
            title = "Imported task",
            createdAt = 1_700_000_000_000L,
        )
        val second = Task(
            id = 2L,
            title = "Imported completed task",
            isDone = true,
            createdAt = 1_700_000_001_000L,
            completedAt = 1_700_000_002_000L,
        )

        repository.importBackup(
            backup = TaskBackup("source-installation-A", listOf(original, second)),
            localInstallationId = "local-installation-B",
            replaceExisting = false,
        )

        var all = database.taskDao().allTasks()
        assertEquals(3, all.size)
        assertEquals("Keep this local task", all.single { it.id == localId }.title)
        val importedLocalId = all.single { it.title == "Imported task" }.id
        assertTrue(importedLocalId != original.id)

        repository.importBackup(
            backup = TaskBackup(
                "source-installation-A",
                listOf(original.copy(title = "Updated imported task"), second),
            ),
            localInstallationId = "local-installation-B",
            replaceExisting = false,
        )

        all = database.taskDao().allTasks()
        assertEquals(3, all.size)
        assertEquals("Keep this local task", all.single { it.id == localId }.title)
        assertEquals(importedLocalId, all.single { it.title == "Updated imported task" }.id)
    }

    @Test
    fun replacingWithForeignBackupRemovesCurrentTasksAndRemainsReimportable() = runTest {
        repository.add("Remove this local task")
        val first = Task(id = 10, title = "Backup task", createdAt = 1_700_000_000_000L)

        repository.importBackup(
            backup = TaskBackup("source-installation-C", listOf(first)),
            localInstallationId = "local-installation-B",
            replaceExisting = true,
        )
        assertEquals(listOf("Backup task"), database.taskDao().allTasks().map { it.title })
        val importedLocalId = database.taskDao().allTasks().single().id

        repository.importBackup(
            backup = TaskBackup("source-installation-C", listOf(first.copy(title = "Updated from backup"))),
            localInstallationId = "local-installation-B",
            replaceExisting = false,
        )
        val restored = database.taskDao().allTasks()
        assertEquals(1, restored.size)
        assertEquals(importedLocalId, restored.single().id)
        assertEquals("Updated from backup", restored.single().title)
    }

    @Test
    fun importingOwnBackupDoesNotForgetForeignTaskIdentityMappings() = runTest {
        val localId = repository.add("Local row")
        val foreignTask = Task(id = 8, title = "Foreign original", createdAt = 1_700_000_000_000L)

        repository.importBackup(
            TaskBackup("foreign-installation", listOf(foreignTask)),
            "local-installation",
            replaceExisting = false,
        )
        val importedId = database.taskDao().allTasks().single { it.title == "Foreign original" }.id
        val ownSnapshot = TaskBackup(
            "local-installation",
            database.taskDao().allTasks().map { it.copy(title = it.title + " (own snapshot)") },
        )
        repository.importBackup(ownSnapshot, "local-installation", replaceExisting = false)

        repository.importBackup(
            TaskBackup("foreign-installation", listOf(foreignTask.copy(title = "Foreign updated"))),
            "local-installation",
            replaceExisting = false,
        )

        val all = database.taskDao().allTasks()
        assertEquals(2, all.size)
        assertEquals("Local row (own snapshot)", all.single { it.id == localId }.title)
        assertEquals(importedId, all.single { it.title == "Foreign updated" }.id)
    }

    @Test
    fun importingOwnInstallationBackupRestoresOriginalTaskIds() = runTest {
        val id = repository.add("Original task")
        val snapshot = TaskBackup(
            sourceInstallationId = "local-installation",
            tasks = listOf(Task(id = id, title = "Restored title", createdAt = 1_700_000_000_000L)),
        )

        repository.importBackup(
            backup = snapshot,
            localInstallationId = "local-installation",
            replaceExisting = false,
        )

        assertEquals(id, database.taskDao().allTasks().single().id)
        assertEquals("Restored title", database.taskDao().allTasks().single().title)
    }

    @Test
    fun widgetRefreshFailureDoesNotTurnSuccessfulTaskWritesIntoSaveFailures() = runTest {
        val refreshFailingRepository = TaskRepository(database.taskDao()) {
            throw IllegalStateException("Widget refresh failed")
        }

        val id = refreshFailingRepository.add("Persist this task")
        assertEquals(
            listOf("Persist this task"),
            refreshFailingRepository.activeTasks.first().map { it.title },
        )

        refreshFailingRepository.edit(id, "Edited task")
        assertEquals(listOf("Edited task"), refreshFailingRepository.activeTasks.first().map { it.title })

        refreshFailingRepository.complete(id)
        assertTrue(refreshFailingRepository.activeTasks.first().isEmpty())
        assertEquals(listOf("Edited task"), refreshFailingRepository.completedTasks.first().map { it.title })

        refreshFailingRepository.restore(id)
        assertEquals(listOf("Edited task"), refreshFailingRepository.activeTasks.first().map { it.title })

        refreshFailingRepository.delete(id)
        assertTrue(refreshFailingRepository.activeTasks.first().isEmpty())
        assertTrue(refreshFailingRepository.completedTasks.first().isEmpty())
    }
}
