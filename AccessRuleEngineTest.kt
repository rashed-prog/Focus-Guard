package com.focusguard.app.domain

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.rules.AccessDecision
import com.focusguard.app.domain.rules.AccessRuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessRuleEngineTest {

    private val now = 1_000_000L
    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"

    /** A policy-valid grant that expires at [expiresAt] (granted [minutes] minutes earlier). */
    private fun grant(
        pkg: String,
        expiresAt: Long = now + 60_000,
        purpose: AccessPurpose = AccessPurpose.EDUCATION,
        goal: String = "learn python",
        minutes: Int = 15,
    ) = AccessGrant(
        id = 1,
        packageName = pkg,
        purpose = purpose,
        goalText = goal,
        grantedAt = expiresAt - minutes * 60_000L,
        expiresAt = expiresAt,
    )

    @Test
    fun appWithoutRuleIsAllowed() {
        assertEquals(AccessDecision.Allow, AccessRuleEngine.decide("com.x", emptyMap(), emptyList(), now))
    }

    @Test
    fun explicitAllowedIsAllowed() {
        val rules = mapOf(ig to AppAccessMode.ALLOWED)
        assertEquals(AccessDecision.Allow, AccessRuleEngine.decide(ig, rules, emptyList(), now))
    }

    @Test
    fun restrictedIsBlockedEvenWithAnActiveGrant() {
        val rules = mapOf(ig to AppAccessMode.RESTRICTED)
        val decision = AccessRuleEngine.decide(ig, rules, listOf(grant(ig)), now)
        assertEquals(AccessDecision.Block, decision)
        assertTrue(decision.needsGuard)
    }

    @Test
    fun conditionalWithoutGrantRequiresPurpose() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        assertEquals(AccessDecision.RequirePurpose, AccessRuleEngine.decide(yt, rules, emptyList(), now))
    }

    @Test
    fun conditionalWithActiveGrantIsAllowed() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        val g = grant(yt)
        val decision = AccessRuleEngine.decide(yt, rules, listOf(g), now)
        assertEquals(AccessDecision.AllowWithGrant(g), decision)
        assertFalse(decision.needsGuard)
    }

    @Test
    fun grantEndsExactlyAtExpiry() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        val g = grant(yt, expiresAt = now)
        assertEquals(AccessDecision.RequirePurpose, AccessRuleEngine.decide(yt, rules, listOf(g), now))
        assertTrue(AccessRuleEngine.decide(yt, rules, listOf(g), now - 1) is AccessDecision.AllowWithGrant)
    }

    @Test
    fun grantIsBoundToItsPackage() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL, "com.other" to AppAccessMode.CONDITIONAL)
        val decision = AccessRuleEngine.decide("com.other", rules, listOf(grant(yt)), now)
        assertEquals(AccessDecision.RequirePurpose, decision)
    }

    @Test
    fun userChangingRuleTakesEffectImmediately() {
        val grants = listOf(grant(yt))
        val conditional = mapOf(yt to AppAccessMode.CONDITIONAL)
        val restricted = mapOf(yt to AppAccessMode.RESTRICTED)
        assertFalse(AccessRuleEngine.decide(yt, conditional, grants, now).needsGuard)
        assertEquals(AccessDecision.Block, AccessRuleEngine.decide(yt, restricted, grants, now))
    }

    @Test
    fun grantCreationValidatesDurationAndGoal() {
        val ok = AccessRuleEngine.createGrant(yt, AccessPurpose.EDUCATION, "  Python tutorial  ", 30, now)
        assertNotNull(ok)
        assertEquals("Python tutorial", ok!!.goalText)
        assertEquals(now + 30 * 60_000L, ok.expiresAt)

        assertNull(AccessRuleEngine.createGrant(yt, AccessPurpose.EDUCATION, "Python", 20, now))
        assertNull(AccessRuleEngine.createGrant(yt, AccessPurpose.WORK, "  ", 15, now))
        assertNull(AccessRuleEngine.createGrant(yt, AccessPurpose.WORK, "ab", 15, now))
        assertNotNull(AccessRuleEngine.createGrant(yt, AccessPurpose.WORK, "review client page", 60, now))
    }

    @Test
    fun entertainmentCanNeverBeGranted() {
        val goals = listOf("", "ab", "watching funny videos")
        listOf(15, 30, 60, 20, 0).forEach { minutes ->
            goals.forEach { goal ->
                assertNull(AccessRuleEngine.createGrant(yt, AccessPurpose.ENTERTAINMENT, goal, minutes, now))
            }
        }
    }

    @Test
    fun entertainmentGoalIsNeverValid() {
        assertFalse(AccessRuleEngine.isGoalValid(AccessPurpose.ENTERTAINMENT, ""))
        assertFalse(AccessRuleEngine.isGoalValid(AccessPurpose.ENTERTAINMENT, "a perfectly long goal"))
        assertFalse(AccessRuleEngine.isGoalValid(null, "a perfectly long goal"))
    }

    @Test
    fun onlyEducationAndWorkAreGrantable() {
        assertEquals(listOf(AccessPurpose.EDUCATION, AccessPurpose.WORK), AccessPurpose.grantable)
        assertTrue(AccessPurpose.EDUCATION.isGrantable)
        assertTrue(AccessPurpose.WORK.isGrantable)
        assertFalse(AccessPurpose.ENTERTAINMENT.isGrantable)
    }

    @Test
    fun legacyEntertainmentGrantInTheDatabaseAllowsNothing() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        val legacy = grant(yt, purpose = AccessPurpose.ENTERTAINMENT)
        assertEquals(AccessDecision.RequirePurpose, AccessRuleEngine.decide(yt, rules, listOf(legacy), now))
        // a real grant next to it still works
        val real = grant(yt, purpose = AccessPurpose.WORK)
        assertEquals(AccessDecision.AllowWithGrant(real), AccessRuleEngine.decide(yt, rules, listOf(legacy, real), now))
    }

    @Test
    fun goalShorterThanThreeCharactersIsRejectedForBothPurposes() {
        listOf(AccessPurpose.EDUCATION, AccessPurpose.WORK).forEach { purpose ->
            assertFalse(AccessRuleEngine.isGoalValid(purpose, ""))
            assertFalse(AccessRuleEngine.isGoalValid(purpose, "  ab  "))
            assertTrue(AccessRuleEngine.isGoalValid(purpose, " abc "))
            assertNull(AccessRuleEngine.createGrant(yt, purpose, "ab", 30, now))
        }
    }

    @Test
    fun grantIsBoundToThePackageItWasCreatedFor() {
        val g = AccessRuleEngine.createGrant(yt, AccessPurpose.EDUCATION, "Python course", 30, now)!!
        assertEquals(yt, g.packageName)
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL, ig to AppAccessMode.CONDITIONAL)
        assertEquals(AccessDecision.RequirePurpose, AccessRuleEngine.decide(ig, rules, listOf(g), now))
        assertTrue(AccessRuleEngine.decide(yt, rules, listOf(g), now) is AccessDecision.AllowWithGrant)
    }

    @Test
    fun guardIsShownAgainWhenTheGrantExpires() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        val g = AccessRuleEngine.createGrant(yt, AccessPurpose.WORK, "client page", 15, now)!!
        assertFalse(AccessRuleEngine.decide(yt, rules, listOf(g), now + 14 * 60_000).needsGuard)
        assertTrue(AccessRuleEngine.decide(yt, rules, listOf(g), now + 15 * 60_000).needsGuard)
    }

    @Test
    fun onlyFifteenThirtySixtyMinutesAreOffered() {
        assertEquals(listOf(15, 30, 60), AccessRuleEngine.ALLOWED_DURATIONS_MINUTES)
    }

    @Test
    fun storedGrantsThatBreakThePolicyAreIgnoredWhenRead() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        val broken = listOf(
            grant(yt, goal = "ab"),                                        // goal shorter than 3
            grant(yt, minutes = 20),                                       // duration not 15/30/60
            grant(yt).copy(expiresAt = now + 61_000),                      // not a whole number of minutes
            grant(yt).copy(grantedAt = now + 120_000),                     // expires before it starts
            grant(yt, purpose = AccessPurpose.ENTERTAINMENT),              // legacy entertainment
            grant("  "),                                                   // blank package name
        )
        broken.forEach {
            val decision = AccessRuleEngine.decide(it.packageName.ifBlank { yt }, rules, listOf(it), now)
            assertEquals("grant=$it", AccessDecision.RequirePurpose, decision)
        }
    }

    @Test
    fun aValidGrantNextToBrokenOnesStillWorks() {
        val rules = mapOf(yt to AppAccessMode.CONDITIONAL)
        val good = grant(yt, purpose = AccessPurpose.WORK, minutes = 60)
        val decision = AccessRuleEngine.decide(yt, rules, listOf(grant(yt, goal = "x"), good), now)
        assertEquals(AccessDecision.AllowWithGrant(good), decision)
    }

    @Test
    fun restrictedAppIsNeverFreedByAnyGrant() {
        val rules = mapOf(ig to AppAccessMode.RESTRICTED)
        AccessPurpose.entries.forEach { purpose ->
            val g = grant(ig, purpose = purpose)
            assertEquals(AccessDecision.Block, AccessRuleEngine.decide(ig, rules, listOf(g), now))
        }
    }
}
