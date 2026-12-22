package com.focusguard.app.core.ui

import androidx.annotation.StringRes
import com.focusguard.app.R
import com.focusguard.app.domain.model.ProfileItemKind

@StringRes
fun ProfileItemKind.titleRes(): Int = when (this) {
    ProfileItemKind.LONG_TERM_GOAL -> R.string.kind_long_goal
    ProfileItemKind.SHORT_TERM_GOAL -> R.string.kind_short_goal
    ProfileItemKind.HABIT_TO_REMOVE -> R.string.kind_habit_remove
    ProfileItemKind.HABIT_TO_BUILD -> R.string.kind_habit_build
}
