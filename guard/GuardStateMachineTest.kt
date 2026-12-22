package com.focusguard.app.guard

import com.focusguard.app.domain.rules.AccessDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardStateMachineTest {

    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"
    private val launcher = "com.android.launcher"
    private val allow = AccessDecision.Allow
    private val block = AccessDecision.Block
    private val ask = AccessDecision.RequirePurpose

    @Test
    fun restrictedAppShowsOnceNotOnEveryTick() {
        val m = GuardStateMachine()
        assertEquals(GuardAction.Show(ig, blocking = true), m.onForeground(ig, block, 0))
        repeat(20) { i -> assertEquals(GuardAction.None, m.onForeground(ig, block, 350L * (i + 1))) }
    }

    @Test
    fun allowedAppNeverShows() {
        val m = GuardStateMachine()
        repeat(10) { assertEquals(GuardAction.None, m.onForeground("com.maps", allow, it * 350L)) }
    }

    @Test
    fun overlayHidesWhenUserLeavesTheApp() {
        val m = GuardStateMachine()
        m.onForeground(ig, block, 0)
        assertEquals(GuardAction.Hide, m.onForeground(launcher, allow, 350))
        assertEquals(GuardStateMachine.State.Idle, m.state)
    }

    @Test
    fun goingBackKeepsOverlayUntilTheSystemLeavesTheApp() {
        val m = GuardStateMachine()
        m.onForeground(ig, block, 0)
        m.onUserLeft(ig, now = 1_000)
        assertEquals(GuardAction.None, m.onForeground(ig, block, 1_350)) // no re-show loop while leaving
        assertEquals(GuardAction.Hide, m.onForeground(launcher, allow, 1_700))
    }

    @Test
    fun ifGoingHomeFailsTheOverlayIsShownAgain() {
        val m = GuardStateMachine(leaveWindowMs = 2_500)
        m.onForeground(ig, block, 0)
        m.onUserLeft(ig, now = 1_000)
        assertEquals(GuardAction.Show(ig, true), m.onForeground(ig, block, 3_600))
    }

    @Test
    fun reopeningAfterLeavingShowsAgain() {
        val m = GuardStateMachine()
        m.onForeground(ig, block, 0)
        m.onUserLeft(ig, 500)
        m.onForeground(launcher, allow, 900)
        assertEquals(GuardAction.Show(ig, true), m.onForeground(ig, block, 5_000))
    }

    @Test
    fun briefUnknownForegroundDoesNotFlicker() {
        val m = GuardStateMachine(nullGraceMs = 1_500)
        m.onForeground(ig, block, 0)
        assertEquals(GuardAction.None, m.onForeground(null, allow, 350))
        assertEquals(GuardAction.None, m.onForeground(null, allow, 900))
        assertEquals(GuardAction.None, m.onForeground(ig, block, 1_000)) // back to same app: still showing
        assertEquals(GuardAction.None, m.onForeground(ig, block, 1_350))
    }

    @Test
    fun longUnknownForegroundHidesTheOverlay() {
        val m = GuardStateMachine(nullGraceMs = 1_500)
        m.onForeground(ig, block, 0)
        m.onForeground(null, allow, 100)
        assertEquals(GuardAction.Hide, m.onForeground(null, allow, 1_700))
    }

    @Test
    fun switchingBetweenTwoGuardedAppsReplacesTheOverlay() {
        val m = GuardStateMachine()
        m.onForeground(ig, block, 0)
        assertEquals(GuardAction.Show(yt, blocking = false), m.onForeground(yt, ask, 400))
    }

    @Test
    fun conditionalFlowGrantThenExpiry() {
        val m = GuardStateMachine(grantWindowMs = 1_500)
        assertEquals(GuardAction.Show(yt, blocking = false), m.onForeground(yt, ask, 0))

        m.onGrantAccepted(yt, now = 2_000)
        // stale "ask" decision right after granting must not bring the overlay back
        assertEquals(GuardAction.None, m.onForeground(yt, ask, 2_350))
        // later the grant is visible to the rule engine
        assertEquals(GuardAction.None, m.onForeground(yt, allow, 4_000))
        // grant expires while the user is still inside
        assertEquals(GuardAction.Show(yt, blocking = false), m.onForeground(yt, ask, 5_000))
    }

    @Test
    fun ruleChangedToRestrictedWhileShowingUpgradesTheOverlay() {
        val m = GuardStateMachine()
        m.onForeground(yt, ask, 0)
        assertEquals(GuardAction.Show(yt, blocking = true), m.onForeground(yt, block, 400))
    }

    @Test
    fun ruleChangedToAllowedWhileShowingHidesTheOverlay() {
        val m = GuardStateMachine()
        m.onForeground(ig, block, 0)
        assertEquals(GuardAction.Hide, m.onForeground(ig, allow, 400))
        assertTrue(m.state is GuardStateMachine.State.Idle)
    }

    @Test
    fun resetAfterLosingPermissionsShowsTheOverlayAgainOnNextSighting() {
        val m = GuardStateMachine()
        m.onForeground(ig, block, 0)
        m.reset() // permissions were revoked, overlay was removed by the service
        assertEquals(GuardStateMachine.State.Idle, m.state)
        assertEquals(GuardAction.Show(ig, true), m.onForeground(ig, block, 10_000))
    }
}
