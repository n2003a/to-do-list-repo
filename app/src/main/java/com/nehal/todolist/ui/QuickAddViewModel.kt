package com.nehal.todolist.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nehal.todolist.data.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Owns widget Quick Add saving so an in-flight database write survives Activity recreation. */
class QuickAddViewModel(
    private val insertTask: suspend (String) -> Unit,
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    fun save(title: String) {
        val clean = title.trim()
        if (clean.isEmpty() || _isSaving.value || _saved.value) return

        // Claim the save synchronously so two rapid taps cannot launch two inserts.
        _isSaving.value = true
        _saveFailed.value = false
        viewModelScope.launch {
            try {
                insertTask(clean)
                _saved.value = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                Log.e(TAG, "Could not save quick-add task", exception)
                _saveFailed.value = true
            } finally {
                _isSaving.value = false
            }
        }
    }

    companion object {
        private const val TAG = "QuickAddViewModel"

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repository = TaskRepository.get(context.applicationContext)
                QuickAddViewModel { title -> repository.add(title) }
            }
        }
    }
}
