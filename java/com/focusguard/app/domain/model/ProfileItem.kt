package com.focusguard.app.domain.model

enum class ProfileItemKind {
    LONG_TERM_GOAL,
    SHORT_TERM_GOAL,
    HABIT_TO_REMOVE,
    HABIT_TO_BUILD,
}

data class ProfileItem(
    val id: Long = 0,
    val kind: ProfileItemKind,
    val text: String,
)
