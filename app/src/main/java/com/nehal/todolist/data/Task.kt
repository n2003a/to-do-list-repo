package com.nehal.todolist.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One task in the to-do list. Stored in a Room table on the phone only. */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)
