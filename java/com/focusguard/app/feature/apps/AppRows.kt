package com.focusguard.app.feature.apps

import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.AppCategory
import com.focusguard.app.domain.model.InstalledApp

/** [mode] is null when the user never set a rule (treated as ALLOWED). */
data class AppRow(val app: InstalledApp, val mode: AppAccessMode?) {
    val effectiveMode: AppAccessMode get() = mode ?: AppAccessMode.ALLOWED
}

enum class ModeFilter { ALL, ALLOWED, CONDITIONAL, RESTRICTED }

/** Pure filter used by the App Management screen (unit-tested). */
fun List<AppRow>.filtered(query: String, mode: ModeFilter, category: AppCategory?): List<AppRow> {
    val q = query.trim()
    return filter { row ->
        val modeOk = when (mode) {
            ModeFilter.ALL -> true
            ModeFilter.ALLOWED -> row.effectiveMode == AppAccessMode.ALLOWED
            ModeFilter.CONDITIONAL -> row.effectiveMode == AppAccessMode.CONDITIONAL
            ModeFilter.RESTRICTED -> row.effectiveMode == AppAccessMode.RESTRICTED
        }
        val categoryOk = category == null || row.app.category == category
        val queryOk = q.isEmpty() ||
            row.app.label.contains(q, ignoreCase = true) ||
            row.app.packageName.contains(q, ignoreCase = true)
        modeOk && categoryOk && queryOk
    }
}
