package com.focusguard.app.guard

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.rules.AccessDecision
import com.focusguard.app.domain.rules.AccessRuleEngine
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardSnapshotHolderTest {

    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"
    private val now = 10_000_000L

    private fun validGrant(pkg: String = yt) = AccessGrant(
        id = 1, packageName = pkg, purpose = AccessPurpose.EDUCATION, goalText = "learn python",
        grantedAt = now - 60_000, expiresAt = now - 60_000 + 15 * 60_000L,
    )

    private fun newFlows() = Pair(
        MutableSharedFlow<Map<String, AppAccessMode>>(replay = 1),
        MutableSharedFlow<List<AccessGrant>>(replay = 1),
    )

    @Test
    fun theDetectionLoopMustNotStartUntilBothRulesAndGrantsAreLoaded() = runTest {
        val (rules, grants) = newFlows()
        val holder = GuardSnapshotHolder(rules, grants)
        backgroundScope.launch { holder.run() }
        var loopStarted = false
        backgroundScope.launch {
            holder.awaitLoaded()
            loopStarted = true
        }
        runCurrent()
        assertNull(holder.current)
        assertFalse(loopStarted)

        rules.tryEmit(mapOf(ig to AppAccessMode.RESTRICTED))
        runCurrent()
        assertNull("rules alone are not enough", holder.current)
        assertFalse(loopStarted)

        grants.tryEmit(emptyList())
        runCurrent()
        assertTrue(loopStarted)
        assertEquals(mapOf(ig to AppAccessMode.RESTRICTED), holder.current!!.rules)
    }

    @Test
    fun grantsAloneAreNotEnoughEither() = runTest {
        val (rules, grants) = newFlows()
        val holder = GuardSnapshotHolder(rules, grants)
        backgroundScope.launch { holder.run() }
        grants.tryEmit(listOf(validGrant()))
        runCurrent()
        assertNull(holder.current)
    }

    @Test
    fun theFirstSnapshotAlreadyContainsTheStoredRulesAndGrants() = runTest {
        // Simulates a restart (or reboot): data exists in the database before the service starts.
        val (rules, grants) = newFlows()
        rules.tryEmit(mapOf(ig to AppAccessMode.RESTRICTED, yt to AppAccessMode.CONDITIONAL))
        grants.tryEmit(listOf(validGrant()))
        val holder = GuardSnapshotHolder(rules, grants)
        backgroundScope.launch { holder.run() }

        val first = holder.awaitLoaded()
        // Never "empty rules": the restricted app is blocked from the very first decision,
        // and the conditional app keeps the user's still-valid grant instead of re-asking.
        assertEquals(AccessDecision.Block, AccessRuleEngine.decide(ig, first.rules, first.grants, now))
        assertTrue(AccessRuleEngine.decide(yt, first.rules, first.grants, now) is AccessDecision.AllowWithGrant)
    }

    @Test
    fun afterTheFirstLoadChangesAreFollowedLive() = runTest {
        val (rules, grants) = newFlows()
        val holder = GuardSnapshotHolder(rules, grants)
        backgroundScope.launch { holder.run() }
        rules.tryEmit(emptyMap())
        grants.tryEmit(emptyList())
        runCurrent()
        assertNotNull(holder.current)

        rules.tryEmit(mapOf(ig to AppAccessMode.RESTRICTED))
        runCurrent()
        assertEquals(AppAccessMode.RESTRICTED, holder.current!!.rules[ig])

        grants.tryEmit(listOf(validGrant()))
        runCurrent()
        assertEquals(1, holder.current!!.grants.size)
    }

    @Test
    fun aNewGrantIsVisibleImmediatelyAndNeverBeforeTheFirstLoad() = runTest {
        val (rules, grants) = newFlows()
        val holder = GuardSnapshotHolder(rules, grants)
        backgroundScope.launch { holder.run() }

        holder.addGrantLocally(validGrant())
        assertNull("must not invent a snapshot before the database was read", holder.current)

        rules.tryEmit(emptyMap())
        grants.tryEmit(emptyList())
        runCurrent()
        holder.addGrantLocally(validGrant())
        assertEquals(1, holder.current!!.grants.size)
    }

    @Test
    fun aFailingFirstReadIsRetriedAndTheLoopStillStartsLater() = runTest {
        var attempts = 0
        val rules = flow<Map<String, AppAccessMode>> {
            attempts++
            if (attempts == 1) throw IllegalStateException("database not ready")
            emit(mapOf(ig to AppAccessMode.RESTRICTED))
            awaitCancellation()
        }
        val grants = flow<List<AccessGrant>> {
            emit(emptyList())
            awaitCancellation()
        }
        val errors = mutableListOf<Throwable>()
        val holder = GuardSnapshotHolder(rules, grants, retryDelayMs = 1_000, onError = { errors += it })
        backgroundScope.launch { holder.run() }

        runCurrent()
        assertNull(holder.current)
        assertEquals(1, errors.size)

        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, attempts)
        assertEquals(AppAccessMode.RESTRICTED, holder.current!!.rules[ig])
    }
}
