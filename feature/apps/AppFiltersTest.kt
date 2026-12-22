package com.focusguard.app.feature.apps

import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.AppCategory
import com.focusguard.app.domain.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFiltersTest {

    private fun row(pkg: String, label: String, cat: AppCategory, mode: AppAccessMode?) =
        AppRow(InstalledApp(pkg, label, cat), mode)

    private val rows = listOf(
        row("com.instagram.android", "Instagram", AppCategory.SOCIAL, AppAccessMode.RESTRICTED),
        row("com.google.android.youtube", "YouTube", AppCategory.VIDEO, AppAccessMode.CONDITIONAL),
        row("com.maps", "Maps", AppCategory.OTHER, null),
        row("com.notes", "Notes", AppCategory.PRODUCTIVITY, AppAccessMode.ALLOWED),
    )

    @Test
    fun unsetAppsCountAsAllowed() {
        val allowed = rows.filtered("", ModeFilter.ALLOWED, null).map { it.app.label }
        assertEquals(listOf("Maps", "Notes"), allowed)
    }

    @Test
    fun filtersByModeAndCategory() {
        assertEquals(listOf("YouTube"), rows.filtered("", ModeFilter.CONDITIONAL, null).map { it.app.label })
        assertEquals(listOf("Instagram"), rows.filtered("", ModeFilter.RESTRICTED, null).map { it.app.label })
        assertEquals(listOf("Notes"), rows.filtered("", ModeFilter.ALL, AppCategory.PRODUCTIVITY).map { it.app.label })
    }

    @Test
    fun searchMatchesLabelOrPackageIgnoringCase() {
        assertEquals(listOf("Instagram"), rows.filtered("insta", ModeFilter.ALL, null).map { it.app.label })
        assertEquals(listOf("YouTube"), rows.filtered("GOOGLE", ModeFilter.ALL, null).map { it.app.label })
        assertEquals(0, rows.filtered("zzz", ModeFilter.ALL, null).size)
    }
}
