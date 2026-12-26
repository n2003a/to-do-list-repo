package com.nehal.todolist.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Maps a task ID from another installation to the local Room row created on import. */
@Entity(
    tableName = "imported_task_origins",
    primaryKeys = ["sourceInstallationId", "sourceTaskId"],
    indices = [Index(value = ["localTaskId"])],
    foreignKeys = [
        ForeignKey(
            entity = Task::class,
            parentColumns = ["id"],
            childColumns = ["localTaskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ImportedTaskOrigin(
    val sourceInstallationId: String,
    val sourceTaskId: Long,
    val localTaskId: Long,
)
