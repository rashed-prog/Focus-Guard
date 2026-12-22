package com.focusguard.app.domain.model

enum class TaskPriority { LOW, MEDIUM, HIGH }

data class Task(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val estimatedMinutes: Int? = null,
    /** 0 = "today" (filled in by the repository). */
    val dueEpochDay: Long = 0,
    val isDone: Boolean = false,
    val doneAt: Long? = null,
)
