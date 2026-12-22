package com.focusguard.app.domain.repository

import com.focusguard.app.domain.model.Task
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    /**
     * Today's tasks: due today, plus unfinished ones carried over from earlier days.
     * Ordered: pending first, then by priority (high first).
     */
    fun observeToday(): Flow<List<Task>>
    suspend fun getToday(): List<Task>

    /** Inserts when [Task.id] is 0, otherwise updates the editable fields. */
    suspend fun save(task: Task): Long
    suspend fun setDone(id: Long, done: Boolean)
    suspend fun delete(id: Long)
}
