package com.focusguard.app.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundTrackerTest {

    private fun ForegroundTracker.resume(pkg: String, cls: String = "Main", t: Long = 0) =
        onEvent(FgEventType.RESUMED, pkg, cls, t)

    private fun ForegroundTracker.pause(pkg: String, cls: String = "Main") =
        onEvent(FgEventType.PAUSED, pkg, cls)

    @Test
    fun resumedPackageBecomesCurrent() {
        val t = ForegroundTracker()
        assertNull(t.current)
        t.resume("a")
        assertEquals("a", t.current)
        t.resume("b")
        assertEquals("b", t.current)
    }

    @Test
    fun lateEventOfThePreviousAppDoesNotChangeTheCurrentApp() {
        val t = ForegroundTracker()
        t.resume("a")
        t.resume("b")
        t.pause("a")
        assertEquals("b", t.current)
        t.pause("b")
        assertNull(t.current)
    }

    @Test
    fun sameAppActivityTransitionNeverLooksLikeLeavingTheApp() {
        // Normal order: A1 paused, then A2 resumed.
        val normal = ForegroundTracker()
        normal.resume("a", "A1")
        normal.pause("a", "A1")
        normal.resume("a", "A2")
        assertEquals("a", normal.current)

        // Out-of-order delivery: A2 resumed BEFORE A1 paused. Must still be "a", not null.
        val reordered = ForegroundTracker()
        reordered.resume("a", "A1")
        reordered.resume("a", "A2")
        reordered.pause("a", "A1")
        assertEquals("a", reordered.current)
        reordered.pause("a", "A2")
        assertNull(reordered.current)
    }

    @Test
    fun replayingTheSameWindowGivesTheSameResult() {
        val t = ForegroundTracker()
        repeat(3) {
            t.resume("a", "A1", 100)
            t.pause("a", "A1")
            t.resume("b", "B1", 200)
        }
        assertEquals("b", t.current)
        assertEquals(200L, t.currentSinceMs)
    }

    @Test
    fun screenOffForgetsTheForegroundApp() {
        val t = ForegroundTracker()
        t.resume("a")
        t.onEvent(FgEventType.SCREEN_OFF, "")
        assertNull(t.current)
        t.resume("a", "Main", 500)
        assertEquals("a", t.current)
    }

    @Test
    fun stoppedActivityIsRemovedLikePaused() {
        val t = ForegroundTracker()
        t.resume("a", "A1")
        t.onEvent(FgEventType.STOPPED, "a", "A1")
        assertNull(t.current)
    }

    @Test
    fun unknownPausedEventIsIgnored() {
        val t = ForegroundTracker()
        t.pause("ghost")
        assertNull(t.current)
    }
}
