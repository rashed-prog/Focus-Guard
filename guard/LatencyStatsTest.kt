package com.focusguard.app.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LatencyStatsTest {

    @Test
    fun emptyHasNoSnapshot() {
        assertNull(LatencyStats().snapshot())
    }

    @Test
    fun computesLastAverageAndMax() {
        val s = LatencyStats()
        listOf(300L, 500L, 400L).forEach(s::record)
        val snap = s.snapshot()!!
        assertEquals(3, snap.count)
        assertEquals(400L, snap.lastMs)
        assertEquals(400L, snap.avgMs)
        assertEquals(500L, snap.maxMs)
    }

    @Test
    fun keepsOnlyTheMostRecentSamplesAndIgnoresNegatives() {
        val s = LatencyStats(capacity = 3)
        (1L..10L).forEach { s.record(it * 100) }
        s.record(-5)
        val snap = s.snapshot()!!
        assertEquals(3, snap.count)
        assertEquals(1000L, snap.lastMs)
        assertEquals(900L, snap.avgMs)
    }
}
