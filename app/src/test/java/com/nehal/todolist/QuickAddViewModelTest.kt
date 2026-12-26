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

@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddViewModelTest {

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
