package com.focusguard.app.data.repository

import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.local.TaskEntity
import com.focusguard.app.domain.model.Task
import com.focusguard.app.domain.repository.TaskRepository
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class RoomTaskRepository(
    db: FocusGuardDatabase,
    private val now: () -> Long = System::currentTimeMillis,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
) : TaskRepository {

    private val dao = db.taskDao()

    /** Emits today's epoch day, and again right after midnight so lists roll over by themselves. */
    private fun todayFlow(): Flow<Long> = flow {
        while (true) {
            emit(today())
            val current = LocalDateTime.now()
            val untilMidnight = Duration.between(current, current.toLocalDate().plusDays(1).atStartOfDay())
            delay(untilMidnight.toMillis() + 1_000)
        }
    }.distinctUntilChanged()

    private fun dayStartMillis(epochDay: Long): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeToday(): Flow<List<Task>> =
        todayFlow().flatMapLatest { day ->
            dao.observeToday(day, dayStartMillis(day)).map { list -> list.map { it.toDomain() }.sortedForDisplay() }
        }

    override suspend fun getToday(): List<Task> =
        today().let { day -> dao.getToday(day, dayStartMillis(day)) }.map { it.toDomain() }.sortedForDisplay()

    override suspend fun save(task: Task): Long {
        val title = task.title.trim()
        if (title.isEmpty()) return task.id
        return if (task.id == 0L) {
            dao.insert(
                TaskEntity(
                    title = title,
                    description = task.description.trim(),
                    priority = task.priority,
                    estimatedMinutes = task.estimatedMinutes,
                    dueEpochDay = if (task.dueEpochDay > 0) task.dueEpochDay else today(),
                    isDone = false,
                    doneAt = null,
                    createdAt = now(),
                ),
            )
        } else {
            dao.updateDetails(task.id, title, task.description.trim(), task.priority, task.estimatedMinutes)
            task.id
        }
    }

    override suspend fun setDone(id: Long, done: Boolean) {
        dao.setDone(id, done, if (done) now() else null)
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

private fun TaskEntity.toDomain() = Task(
    id = id,
    title = title,
    description = description,
    priority = priority,
    estimatedMinutes = estimatedMinutes,
    dueEpochDay = dueEpochDay,
    isDone = isDone,
    doneAt = doneAt,
)

private fun List<Task>.sortedForDisplay(): List<Task> =
    sortedWith(compareBy<Task>({ it.isDone }, { -it.priority.ordinal }, { it.id }))
