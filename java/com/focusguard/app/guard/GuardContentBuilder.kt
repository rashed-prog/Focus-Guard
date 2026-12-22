package com.focusguard.app.guard

import com.focusguard.app.domain.model.ProfileItemKind
import com.focusguard.app.domain.repository.InstalledAppsProvider
import com.focusguard.app.domain.repository.ProfileRepository
import com.focusguard.app.domain.repository.RoleModelRepository
import com.focusguard.app.domain.repository.TaskRepository
import com.focusguard.app.domain.repository.UserPrefsRepository
import com.focusguard.app.domain.rules.QuotePicker
import kotlinx.coroutines.flow.first

class GuardContentBuilder(
    private val profiles: ProfileRepository,
    private val roleModels: RoleModelRepository,
    private val tasks: TaskRepository,
    private val apps: InstalledAppsProvider,
    private val prefs: UserPrefsRepository,
    private val quotePicker: QuotePicker = QuotePicker(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun build(packageName: String, blocking: Boolean): GuardContent {
        val candidates = roleModels.getAll().flatMap { rm ->
            rm.quotes.map { QuotePicker.Candidate(it, rm.roleModel.name) }
        }
        val picked = quotePicker.pick(candidates, prefs.lastQuoteId.first())
        if (picked != null) prefs.setLastQuoteId(picked.quote.id)

        val goals = profiles.observeItems().first()
            .filter { it.kind == ProfileItemKind.LONG_TERM_GOAL }
            .map { it.text }

        val today = tasks.getToday()
        val taskSummary = if (today.isEmpty()) {
            null
        } else {
            val pending = today.filter { !it.isDone }
            GuardTaskSummary(
                remainingTitles = pending.take(MAX_TASK_TITLES).map { it.title },
                remainingCount = pending.size,
                doneCount = today.size - pending.size,
            )
        }

        return GuardContent(
            packageName = packageName,
            appLabel = apps.labelOf(packageName),
            blocking = blocking,
            quote = picked?.let {
                GuardQuote(text = it.quote.text, author = it.authorName, source = it.quote.source)
            },
            longTermGoals = goals,
            tasks = taskSummary,
            nowMillis = clock(),
        )
    }

    private companion object {
        const val MAX_TASK_TITLES = 3
    }
}
