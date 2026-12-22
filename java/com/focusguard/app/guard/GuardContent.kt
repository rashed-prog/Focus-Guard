package com.focusguard.app.guard

data class GuardQuote(val text: String, val author: String, val source: String)

data class GuardTaskSummary(
    val remainingTitles: List<String>,
    val remainingCount: Int,
    val doneCount: Int,
)

/** Everything the stop screen shows. Only real, user-entered data: nothing is invented. */
data class GuardContent(
    val packageName: String,
    val appLabel: String,
    val blocking: Boolean,
    val quote: GuardQuote?,
    val longTermGoals: List<String>,
    /** null when the user has no tasks for today (the section is then hidden). */
    val tasks: GuardTaskSummary?,
    val nowMillis: Long,
)
