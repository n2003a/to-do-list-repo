package com.nehal.todolist.ui

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nehal.todolist.data.EncryptedTaskBackupCodec
import com.nehal.todolist.data.InvalidTaskBackupException
import com.nehal.todolist.data.TaskBackup
import com.nehal.todolist.data.TaskRepository
import com.nehal.todolist.data.TaskBackupTooLargeException
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TaskBackupOperation { EXPORT, IMPORT }
enum class TaskBackupFailure { INVALID_OR_WRONG_PASSWORD, TOO_LARGE, STORAGE }

sealed interface TaskBackupState {
    data object Idle : TaskBackupState
    data class Working(val operation: TaskBackupOperation) : TaskBackupState
    data class ImportReady(val backup: TaskBackup) : TaskBackupState
    data class Success(
        val operation: TaskBackupOperation,
        val taskCount: Int,
        val replacedExisting: Boolean = false,
    ) : TaskBackupState
    data class Failure(val reason: TaskBackupFailure) : TaskBackupState
}

private class BackupFileTooLargeException : IOException("Backup exceeds the size limit")

/** Handles user-selected document streams, encryption and restoration outside the Compose UI. */
class TaskBackupViewModel(
    private val repository: TaskRepository,
    private val contentResolver: ContentResolver,
    private val localInstallationId: String,
) : ViewModel() {
    private val _state = MutableStateFlow<TaskBackupState>(TaskBackupState.Idle)
    val state: StateFlow<TaskBackupState> = _state.asStateFlow()
    private var pendingPassword: CharArray? = null

    fun providePassword(password: CharArray) {
        pendingPassword?.fill('\u0000')
        pendingPassword = password.copyOf()
        password.fill('\u0000')
    }

    fun discardPendingPassword() {
        pendingPassword?.fill('\u0000')
        pendingPassword = null
        if (_state.value !is TaskBackupState.Working) _state.value = TaskBackupState.Idle
    }

    fun exportTo(uri: Uri) {
        val secret = takePassword() ?: return fail(TaskBackupFailure.STORAGE)
        _state.value = TaskBackupState.Working(TaskBackupOperation.EXPORT)
        viewModelScope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    val tasks = repository.backupSnapshot()
                    val encrypted = EncryptedTaskBackupCodec.encrypt(
                        TaskBackup(localInstallationId, tasks),
                        secret.copyOf(),
                    )
                    try {
                        val stream = contentResolver.openOutputStream(uri, "w")
                            ?: throw IOException("Selected document is not writable")
                        stream.use { it.write(encrypted); it.flush() }
                        tasks.size
                    } finally {
                        encrypted.fill(0)
                    }
                }
                _state.value = TaskBackupState.Success(TaskBackupOperation.EXPORT, count)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e(TAG, "Encrypted task export failed", failure)
                _state.value = TaskBackupState.Failure(mapFailure(failure))
            } finally {
                secret.fill('\u0000')
            }
        }
    }

    fun prepareImport(uri: Uri) {
        val secret = takePassword() ?: return fail(TaskBackupFailure.STORAGE)
        _state.value = TaskBackupState.Working(TaskBackupOperation.IMPORT)
        viewModelScope.launch {
            try {
                val backup = withContext(Dispatchers.IO) {
                    val stream = contentResolver.openInputStream(uri)
                        ?: throw IOException("Selected document is not readable")
                    val bytes = stream.use(::readBounded)
                    try {
                        EncryptedTaskBackupCodec.decrypt(bytes, secret.copyOf())
                    } finally {
                        bytes.fill(0)
                    }
                }
                _state.value = TaskBackupState.ImportReady(backup)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e(TAG, "Encrypted task import validation failed", failure)
                _state.value = TaskBackupState.Failure(mapFailure(failure))
            } finally {
                secret.fill('\u0000')
            }
        }
    }

    fun confirmImport(replaceExisting: Boolean) {
        val ready = _state.value as? TaskBackupState.ImportReady ?: return
        _state.value = TaskBackupState.Working(TaskBackupOperation.IMPORT)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.importBackup(ready.backup, localInstallationId, replaceExisting)
                }
                _state.value = TaskBackupState.Success(
                    TaskBackupOperation.IMPORT,
                    ready.backup.tasks.size,
                    replaceExisting,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e(TAG, "Database restore failed", failure)
                _state.value = TaskBackupState.Failure(mapFailure(failure))
            }
        }
    }

    fun cancelImportPreview() {
        if (_state.value is TaskBackupState.ImportReady) _state.value = TaskBackupState.Idle
    }

    fun dismissStatus() {
        if (_state.value is TaskBackupState.Success || _state.value is TaskBackupState.Failure) {
            _state.value = TaskBackupState.Idle
        }
    }

    private fun takePassword(): CharArray? = pendingPassword.also { pendingPassword = null }

    private fun fail(reason: TaskBackupFailure) {
        _state.value = TaskBackupState.Failure(reason)
    }

    private fun mapFailure(failure: Exception): TaskBackupFailure = when (failure) {
        is InvalidTaskBackupException -> TaskBackupFailure.INVALID_OR_WRONG_PASSWORD
        is BackupFileTooLargeException, is TaskBackupTooLargeException -> TaskBackupFailure.TOO_LARGE
        else -> TaskBackupFailure.STORAGE
    }

    private fun readBounded(input: java.io.InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > EncryptedTaskBackupCodec.MAX_BACKUP_BYTES) throw BackupFileTooLargeException()
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    override fun onCleared() {
        pendingPassword?.fill('\u0000')
        pendingPassword = null
        super.onCleared()
    }

    companion object {
        private const val TAG = "TaskBackupViewModel"

        fun factory(context: Context, localInstallationId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    TaskBackupViewModel(
                        TaskRepository.get(context.applicationContext),
                        context.applicationContext.contentResolver,
                        localInstallationId,
                    )
                }
            }
    }
}
