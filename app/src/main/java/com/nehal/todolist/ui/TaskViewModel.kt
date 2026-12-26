package com.nehal.todolist.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nehal.todolist.data.Task
import com.nehal.todolist.data.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(private val repository: TaskRepository) : ViewModel() {

    val active: StateFlow<List<Task>> = repository.activeTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completed: StateFlow<List<Task>> = repository.completedTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _actionFailureCount = MutableStateFlow(0)
    val actionFailureCount: StateFlow<Int> = _actionFailureCount.asStateFlow()

    fun add(
        title: String,
        onSuccess: () -> Unit = {},
        onFailure: (() -> Unit)? = null,
    ) = launchAction(
        action = { repository.add(title) },
        onSuccess = onSuccess,
        onFailure = onFailure,
    )

    fun edit(
        id: Long,
        title: String,
        onSuccess: () -> Unit = {},
        onFailure: (() -> Unit)? = null,
    ) = launchAction(
        action = { repository.edit(id, title) },
        onSuccess = onSuccess,
        onFailure = onFailure,
    )

    fun complete(id: Long) = launchAction(action = { repository.complete(id) })
    fun restore(id: Long) = launchAction(action = { repository.restore(id) })
    fun delete(id: Long) = launchAction(action = { repository.delete(id) })
    fun clearCompleted() = launchAction(action = { repository.clearCompleted() })

    private fun launchAction(
        action: suspend () -> Unit,
        onSuccess: () -> Unit = {},
        onFailure: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            try {
                action()
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                Log.e(TAG, "Task action failed", exception)
                if (onFailure != null) {
                    onFailure()
                } else {
                    _actionFailureCount.value += 1
                }
            }
        }
    }

    companion object {
        private const val TAG = "TaskViewModel"

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer { TaskViewModel(TaskRepository.get(context)) }
        }
    }
}
