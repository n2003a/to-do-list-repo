package com.nehal.todolist

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.data.AppDatabase
import com.nehal.todolist.data.TaskRepository
import com.nehal.todolist.ui.QuickAddViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QuickAddViewModelTest {

    @Test
    fun rapidRepeatedSaveCallsInsertOnlyOneTask() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))

        try {
            val viewModel = QuickAddViewModel(TaskRepository(database.taskDao()))

            viewModel.save("Add this once")
            viewModel.save("Add this once")

            assertTrue(viewModel.isSaving.value)
            advanceUntilIdle()

            assertFalse(viewModel.isSaving.value)
            assertTrue(viewModel.saved.value)
            assertEquals(
                listOf("Add this once"),
                TaskRepository(database.taskDao()).activeTasks.first().map { it.title },
            )
        } finally {
            Dispatchers.resetMain()
            database.close()
        }
    }
}
