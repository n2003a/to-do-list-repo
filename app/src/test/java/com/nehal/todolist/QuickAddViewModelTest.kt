package com.nehal.todolist

import com.nehal.todolist.ui.QuickAddViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddViewModelTest {

    @Test
    fun failedInsertCanBeRetriedWithoutLosingTheDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val attempts = mutableListOf<String>()

        try {
            val viewModel = QuickAddViewModel { title ->
                attempts += title
                if (attempts.size == 1) throw IllegalStateException("Database unavailable")
            }

            viewModel.save("  Retry this task  ")
            advanceUntilIdle()

            assertEquals(listOf("Retry this task"), attempts)
            assertFalse(viewModel.isSaving.value)
            assertTrue(viewModel.saveFailed.value)
            assertFalse(viewModel.saved.value)

            viewModel.save("  Retry this task  ")
            advanceUntilIdle()

            assertEquals(listOf("Retry this task", "Retry this task"), attempts)
            assertFalse(viewModel.isSaving.value)
            assertFalse(viewModel.saveFailed.value)
            assertTrue(viewModel.saved.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun rapidRepeatedSaveCallsSubmitOnlyOneInsert() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val insertStarted = CompletableDeferred<Unit>()
        val allowInsertToFinish = CompletableDeferred<Unit>()
        val savedTitles = mutableListOf<String>()

        try {
            val viewModel = QuickAddViewModel { title ->
                insertStarted.complete(Unit)
                allowInsertToFinish.await()
                savedTitles += title
            }

            viewModel.save(" Add this once ")
            viewModel.save("Add this twice")

            assertTrue(viewModel.isSaving.value)
            runCurrent()
            assertTrue(insertStarted.isCompleted)
            assertEquals(0, savedTitles.size)
            assertTrue(viewModel.isSaving.value)

            allowInsertToFinish.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.isSaving.value)
            assertTrue(viewModel.saved.value)
            assertFalse(viewModel.saveFailed.value)
            assertEquals(listOf("Add this once"), savedTitles)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
