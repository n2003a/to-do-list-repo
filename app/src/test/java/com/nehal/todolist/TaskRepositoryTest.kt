package com.nehal.todolist

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.data.TaskRepository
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
    fun everyChangeAsksForAWidgetRefresh() = runTest {
        val id = repository.add("A")
        repository.edit(id, "B")
        repository.complete(id)
        repository.restore(id)
        repository.delete(id)
        assertEquals(5, changeCount)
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
