package com.focusguard.app.core

import com.focusguard.app.core.util.Digits
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.rules.SuggestedApps
import com.focusguard.app.guard.GuardStatus
import com.focusguard.app.guard.computeGuardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiscTest {

    @Test
    fun guardStatusReflectsRealState() {
        assertEquals(GuardStatus.DISABLED, computeGuardStatus(enabled = false, running = true, coreGranted = true))
        assertEquals(GuardStatus.PERMISSION_MISSING, computeGuardStatus(enabled = true, running = true, coreGranted = false))
        assertEquals(GuardStatus.SERVICE_STOPPED, computeGuardStatus(enabled = true, running = false, coreGranted = true))
        assertEquals(GuardStatus.ACTIVE, computeGuardStatus(enabled = true, running = true, coreGranted = true))
    }

    @Test
    fun digitsAreNormalizedForNumericFields() {
        assertEquals(45, Digits.parsePositiveInt("\u06F4\u06F5"))
        assertNull(Digits.parsePositiveInt("0"))
        assertNull(Digits.parsePositiveInt("2000", max = 1440))
        assertNull(Digits.parsePositiveInt("x"))
    }

    @Test
    fun starterSuggestionsAreOnlySuggestions() {
        assertEquals(AppAccessMode.RESTRICTED, SuggestedApps.modes["com.instagram.android"])
        assertEquals(AppAccessMode.CONDITIONAL, SuggestedApps.modes["com.google.android.youtube"])
        assertEquals(AppAccessMode.RESTRICTED, SuggestedApps.modes["com.reddit.frontpage"])
    }
}
