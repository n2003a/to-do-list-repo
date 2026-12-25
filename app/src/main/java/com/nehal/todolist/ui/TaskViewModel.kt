package com.nehal.todolist.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nehal.todolist.data.Task
import com.nehal.todolist.data.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(private val repository: TaskRepository) : ViewModel() {

    val active: StateFlow<List<Task>> = repository.activeTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completed: StateFlow<List<Task>> = repository.completedTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(title: String) = launchAction { repository.add(title) }
    fun edit(id: Long, title: String) = launchAction { repository.edit(id, title) }
    fun complete(id: Long) = launchAction { repository.complete(id) }
    fun restore(id: Long) = launchAction { repository.restore(id) }
    fun delete(id: Long) = launchAction { repository.delete(id) }
    fun clearCompleted() = launchAction { repository.clearCompleted() }

    private fun launchAction(action: suspend () -> Unit) {
        viewModelScope.launch { runCatching { action() } }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer { TaskViewModel(TaskRepository.get(context)) }
        }
    }
}
