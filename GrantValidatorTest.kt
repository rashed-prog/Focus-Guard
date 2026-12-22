package com.focusguard.app.domain

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.rules.GrantValidator
import com.focusguard.app.domain.rules.GrantValidator.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class GrantValidatorTest {

    private val yt = "com.google.android.youtube"
    private val conditional = AppAccessMode.CONDITIONAL

    private fun request(
        pkg: String = yt,
        purpose: AccessPurpose = AccessPurpose.EDUCATION,
        goal: String = "learn python",
        minutes: Int = 15,
        mode: AppAccessMode? = conditional,
    ) = GrantValidator.validateRequest(pkg, purpose, goal, minutes, mode)

    @Test
    fun aWellFormedRequestIsValid() {
        listOf(AccessPurpose.EDUCATION, AccessPurpose.WORK).forEach { purpose ->
            listOf(15, 30, 60).forEach { minutes ->
                assertEquals(Verdict.VALID, request(purpose = purpose, minutes = minutes))
            }
        }
    }

    @Test
    fun onlyConditionalAppsCanReceiveAGrant() {
        assertEquals(Verdict.APP_NOT_CONDITIONAL, request(mode = AppAccessMode.RESTRICTED))
        assertEquals(Verdict.APP_NOT_CONDITIONAL, request(mode = AppAccessMode.ALLOWED))
        assertEquals(Verdict.APP_NOT_CONDITIONAL, request(mode = null))
    }

    @Test
    fun entertainmentIsNeverAllowed() {
        assertEquals(Verdict.PURPOSE_NOT_ALLOWED, request(purpose = AccessPurpose.ENTERTAINMENT))
        assertEquals(listOf(AccessPurpose.EDUCATION, AccessPurpose.WORK), AccessPurpose.entries.filter { it.isGrantable })
    }

    @Test
    fun goalMustHaveAtLeastThreeCharactersAfterTrimming() {
        assertEquals(Verdict.GOAL_TOO_SHORT, request(goal = ""))
        assertEquals(Verdict.GOAL_TOO_SHORT, request(goal = "   "))
        assertEquals(Verdict.GOAL_TOO_SHORT, request(goal = "  ab  "))
        assertEquals(Verdict.VALID, request(goal = " abc "))
    }

    @Test
    fun durationMustBeFifteenThirtyOrSixty() {
        listOf(-15, 0, 1, 5, 14, 16, 20, 45, 61, 90, 120).forEach {
            assertEquals("minutes=$it", Verdict.BAD_DURATION, request(minutes = it))
        }
    }

    @Test
    fun blankPackageIsRejected() {
        assertEquals(Verdict.BAD_PACKAGE, request(pkg = ""))
        assertEquals(Verdict.BAD_PACKAGE, request(pkg = "  "))
    }

    private fun grant(from: Long, until: Long, goal: String = "learn python", purpose: AccessPurpose = AccessPurpose.WORK) =
        AccessGrant(packageName = yt, purpose = purpose, goalText = goal, grantedAt = from, expiresAt = until)

    @Test
    fun storedGrantDurationMustBeExactlyAnAllowedNumberOfMinutes() {
        val t = 1_000_000L
        assertEquals(Verdict.VALID, GrantValidator.validate(grant(t, t + 15 * 60_000L), conditional))
        assertEquals(Verdict.VALID, GrantValidator.validate(grant(t, t + 60 * 60_000L), conditional))
        assertEquals(Verdict.BAD_DURATION, GrantValidator.validate(grant(t, t + 15 * 60_000L + 1), conditional))
        assertEquals(Verdict.BAD_DURATION, GrantValidator.validate(grant(t, t + 20 * 60_000L), conditional))
        assertEquals(Verdict.BAD_DURATION, GrantValidator.validate(grant(t, t), conditional))
        assertEquals(Verdict.BAD_DURATION, GrantValidator.validate(grant(t, t - 15 * 60_000L), conditional))
    }

    @Test
    fun storedGrantIsCheckedAgainstTheCurrentRule() {
        val g = grant(0, 15 * 60_000L)
        assertEquals(Verdict.APP_NOT_CONDITIONAL, GrantValidator.validate(g, AppAccessMode.RESTRICTED))
        assertEquals(Verdict.PURPOSE_NOT_ALLOWED, GrantValidator.validate(g.copy(purpose = AccessPurpose.ENTERTAINMENT), conditional))
        assertEquals(Verdict.GOAL_TOO_SHORT, GrantValidator.validate(g.copy(goalText = "ab"), conditional))
    }
}
