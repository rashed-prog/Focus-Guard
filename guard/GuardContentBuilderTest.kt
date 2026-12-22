package com.focusguard.app.guard

import com.focusguard.app.domain.model.Quote
import com.focusguard.app.domain.model.RoleModel
import com.focusguard.app.domain.model.RoleModelWithQuotes
import com.focusguard.app.domain.model.Task
import com.focusguard.app.domain.rules.QuotePicker
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuardContentBuilderTest {

    private val ig = "com.instagram.android"

    private fun roleModel(id: Long, name: String, vararg quotes: Pair<Long, String>) = RoleModelWithQuotes(
        RoleModel(id = id, name = name),
        quotes.map { (qid, text) -> Quote(id = qid, roleModelId = id, text = text, source = "src$qid") },
    )

    private fun builder(
        goals: List<String> = emptyList(),
        roleModels: List<RoleModelWithQuotes> = emptyList(),
        tasks: List<Task> = emptyList(),
        prefs: FakeUserPrefs = FakeUserPrefs(),
        seed: Int = 1,
    ) = GuardContentBuilder(
        profiles = FakeProfileRepository(goals),
        roleModels = FakeRoleModelRepository(roleModels),
        tasks = FakeTaskRepository(tasks),
        apps = FakeAppsProvider(mapOf(ig to "Instagram")),
        prefs = prefs,
        quotePicker = QuotePicker(Random(seed)),
        clock = { 123L },
    )

    @Test
    fun quoteAuthorIsTheRoleModelThatOwnsTheQuote() = runTest {
        val content = builder(
            roleModels = listOf(
                roleModel(1, "Ada", 10L to "Quote of Ada"),
                roleModel(2, "Bob", 20L to "Quote of Bob"),
            ),
        ).build(ig, blocking = true)

        val quote = content.quote!!
        val expectedAuthor = if (quote.text == "Quote of Ada") "Ada" else "Bob"
        assertEquals(expectedAuthor, quote.author)
        assertEquals(if (quote.text == "Quote of Ada") "src10" else "src20", quote.source)
        assertEquals("Instagram", content.appLabel)
        assertEquals(true, content.blocking)
    }

    @Test
    fun theQuoteShownLastTimeIsNotShownAgainImmediately() = runTest {
        val prefs = FakeUserPrefs()
        val rms = listOf(roleModel(1, "Ada", 10L to "A", 11L to "B", 12L to "C"))
        var previous: String? = null
        repeat(30) { i ->
            val text = builder(roleModels = rms, prefs = prefs, seed = i).build(ig, true).quote!!.text
            assertNotEquals(previous, text)
            previous = text
        }
    }

    @Test
    fun withoutQuotesTheUsersOwnGoalsAreUsedAndNothingIsInvented() = runTest {
        val content = builder(goals = listOf("Finish the thesis", "Get fit")).build(ig, blocking = false)
        assertNull(content.quote)
        assertEquals(listOf("Finish the thesis", "Get fit"), content.longTermGoals)
        assertEquals(false, content.blocking)
    }

    @Test
    fun noQuotesAndNoGoalsGivesAnEmptyButValidScreen() = runTest {
        val content = builder().build(ig, blocking = true)
        assertNull(content.quote)
        assertEquals(emptyList<String>(), content.longTermGoals)
        assertNull(content.tasks)
    }

    @Test
    fun todaysRealTasksAreSummarized() = runTest {
        val tasks = listOf(
            Task(id = 1, title = "t1"),
            Task(id = 2, title = "t2"),
            Task(id = 3, title = "t3"),
            Task(id = 4, title = "t4"),
            Task(id = 5, title = "finished", isDone = true),
        )
        val summary = builder(tasks = tasks).build(ig, true).tasks!!
        assertEquals(4, summary.remainingCount)
        assertEquals(1, summary.doneCount)
        assertEquals(listOf("t1", "t2", "t3"), summary.remainingTitles)
    }

    @Test
    fun noTasksMeansNoTaskSection() = runTest {
        assertNull(builder(tasks = emptyList()).build(ig, true).tasks)
    }

    @Test
    fun allTasksDoneIsReportedAsZeroRemaining() = runTest {
        val summary = builder(tasks = listOf(Task(id = 1, title = "x", isDone = true))).build(ig, true).tasks!!
        assertEquals(0, summary.remainingCount)
        assertEquals(1, summary.doneCount)
    }
}
