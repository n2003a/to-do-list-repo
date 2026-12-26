package com.nehal.todolist.data

/** Decrypted backup contents. These values are only held in memory while an import is pending. */
data class TaskBackup(
    val sourceInstallationId: String,
    val tasks: List<Task>,
)
