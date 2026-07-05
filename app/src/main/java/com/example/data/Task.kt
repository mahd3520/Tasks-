package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Priority {
    HIGH, MEDIUM, LOW
}

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val priority: Priority,
    val dueDate: Long?, // Nullable timestamp in ms
    val isCompleted: Boolean = false,
    val isReminderSet: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
