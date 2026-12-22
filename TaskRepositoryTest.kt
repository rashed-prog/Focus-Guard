package com.focusguard.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.repository.RoomTaskRepository
import com.focusguard.app.domain.model.Task
import com.focusguard.app.domain.model.TaskPriority
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskRepositoryTest {

    private lateinit var db: FocusGuardDatabase
    private lateinit var repo: RoomTaskRepository
    private val today = 100L
    private var clock = 5_000L

    private fun dayStartMillis(epochDay: Long): Long =
        java.time.LocalDate.ofEpochDay(epochDay).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        db = inMemoryDb()
        repo = RoomTaskRepository(db, now = { clock }, today = { today })
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun newTaskDefaultsToToday() = runTest {
        repo.save(Task(title = "Write report", priority = TaskPriority.HIGH, estimatedMinutes = 45))
        val t = repo.observeToday().first().single()
        assertEquals("Write report", t.title)
        assertEquals(today, t.dueEpochDay)
        assertEquals(45, t.estimatedMinutes)
        assertEquals(TaskPriority.HIGH, t.priority)
    }

    @Test
    fun todayListHasTodayAndCarriedOverPendingTasksOnly() = runTest {
        repo.save(Task(title = "today"))
        repo.save(Task(title = "pending yesterday", dueEpochDay = today - 1))
        val doneYesterday = repo.save(Task(title = "done yesterday", dueEpochDay = today - 1))
        repo.setDone(doneYesterday, true)
        repo.save(Task(title = "tomorrow", dueEpochDay = today + 1))

        val titles = repo.getToday().map { it.title }.toSet()
        assertEquals(setOf("today", "pending yesterday"), titles)
    }

    @Test
    fun pendingTasksComeFirstThenHigherPriority() = runTest {
        val a = repo.save(Task(title = "low", priority = TaskPriority.LOW))
        repo.save(Task(title = "high", priority = TaskPriority.HIGH))
        repo.save(Task(title = "medium", priority = TaskPriority.MEDIUM))
        val done = repo.save(Task(title = "done high", priority = TaskPriority.HIGH))
        repo.setDone(done, true)

        assertEquals(listOf("high", "medium", "low", "done high"), repo.observeToday().first().map { it.title })
        assertTrue(a > 0)
    }

    @Test
    fun editMarkDoneAndDelete() = runTest {
        val id = repo.save(Task(title = "Old"))
        repo.save(Task(id = id, title = "New", description = "d", priority = TaskPriority.LOW, estimatedMinutes = 10))
        repo.setDone(id, true)

        val t = repo.getToday().single()
        assertEquals("New", t.title)
        assertEquals("d", t.description)
        assertTrue(t.isDone)
        assertEquals(5_000L, t.doneAt)

        repo.setDone(id, false)
        assertEquals(null, repo.getToday().single().doneAt)

        repo.delete(id)
        assertTrue(repo.getToday().isEmpty())
    }

    @Test
    fun blankTitleIsIgnored() = runTest {
        repo.save(Task(title = "   "))
        assertTrue(repo.getToday().isEmpty())
    }

    @Test
    fun aCarriedOverTaskFinishedTodayStaysVisibleAndCountsAsDone() = runTest {
        val id = repo.save(Task(title = "from yesterday", dueEpochDay = today - 1))
        assertEquals(1, repo.getToday().count { !it.isDone })

        clock = dayStartMillis(today) + 3_600_000 // finished one hour into today
        repo.setDone(id, true)

        val t = repo.getToday().single()
        assertEquals("from yesterday", t.title)
        assertTrue(t.isDone)
    }

    @Test
    fun aTaskFinishedOnAnEarlierDayDoesNotAppearToday() = runTest {
        clock = dayStartMillis(today - 1) + 3_600_000
        val id = repo.save(Task(title = "old", dueEpochDay = today - 1))
        repo.setDone(id, true)
        assertTrue(repo.getToday().isEmpty())
    }

    @Test
    fun remainingTasksAreCountedFromRealData() = runTest {
        repo.save(Task(title = "a"))
        repo.save(Task(title = "b"))
        val done = repo.save(Task(title = "c"))
        repo.setDone(done, true)
        val list = repo.observeToday().first()
        assertEquals(2, list.count { !it.isDone })
        assertEquals(1, list.count { it.isDone })
    }
}
