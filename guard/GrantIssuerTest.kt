package com.focusguard.app.guard

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.repository.AccessGrantRepository
import com.focusguard.app.domain.repository.GuardEventRepository
import com.focusguard.app.domain.rules.GrantValidator.Verdict
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrantIssuerTest {

    private class FakeGrants(var storedId: Long = 1, var failure: Exception? = null) : AccessGrantRepository {
        val created = mutableListOf<AccessGrant>()
        override fun observeGrants(): Flow<List<AccessGrant>> = flowOf(emptyList())
        override suspend fun create(grant: AccessGrant): Long {
            failure?.let { throw it }
            created += grant
            return storedId
        }
        override suspend fun purgeExpired(before: Long) = Unit
        override suspend fun purgeLegacyEntertainment(): Int = 0
    }

    private class FakeEvents(var failure: Exception? = null) : GuardEventRepository {
        val recorded = mutableListOf<Pair<String, GuardEventType>>()
        override suspend fun record(packageName: String, type: GuardEventType, timestamp: Long) {
            failure?.let { throw it }
            recorded += packageName to type
        }
        override fun observeCount(type: GuardEventType, since: Long): Flow<Int> = flowOf(0)
    }

    private val yt = "com.google.android.youtube"
    private val now = 5_000_000L
    private val grants = FakeGrants()
    private val events = FakeEvents()
    private val issuer = GrantIssuer(grants, events)

    private suspend fun issue(
        purpose: AccessPurpose = AccessPurpose.EDUCATION,
        goal: String = "Python tutorial",
        minutes: Int = 30,
        mode: AppAccessMode? = AppAccessMode.CONDITIONAL,
        pkg: String = yt,
    ) = issuer.issue(pkg, purpose, goal, minutes, mode, now)

    @Test
    fun aValidRequestIsStoredAndCounted() = runTest {
        val result = issue()
        val grant = (result as GrantIssuer.Result.Granted).grant
        assertEquals(yt, grant.packageName)
        assertEquals(now + 30 * 60_000L, grant.expiresAt)
        assertEquals(listOf(grant), grants.created)
        assertEquals(listOf(yt to GuardEventType.GRANTED), events.recorded)
    }

    @Test
    fun entertainmentIsRefusedWithoutTouchingTheDatabase() = runTest {
        listOf(15, 30, 60).forEach { minutes ->
            val result = issue(purpose = AccessPurpose.ENTERTAINMENT, goal = "watching funny videos", minutes = minutes)
            assertEquals(GrantIssuer.Result.Rejected(Verdict.PURPOSE_NOT_ALLOWED), result)
        }
        assertTrue(grants.created.isEmpty())
        assertTrue(events.recorded.isEmpty())
    }

    @Test
    fun appsThatAreNotConditionalNeverGetAGrant() = runTest {
        listOf(AppAccessMode.RESTRICTED, AppAccessMode.ALLOWED, null).forEach { mode ->
            assertEquals(GrantIssuer.Result.Rejected(Verdict.APP_NOT_CONDITIONAL), issue(mode = mode))
        }
        assertTrue(grants.created.isEmpty())
    }

    @Test
    fun shortGoalsAndBadDurationsAreRefused() = runTest {
        assertEquals(GrantIssuer.Result.Rejected(Verdict.GOAL_TOO_SHORT), issue(goal = "ab"))
        assertEquals(GrantIssuer.Result.Rejected(Verdict.GOAL_TOO_SHORT), issue(purpose = AccessPurpose.WORK, goal = "  "))
        assertEquals(GrantIssuer.Result.Rejected(Verdict.BAD_DURATION), issue(minutes = 20))
        assertEquals(GrantIssuer.Result.Rejected(Verdict.BAD_DURATION), issue(minutes = 0))
        assertEquals(GrantIssuer.Result.Rejected(Verdict.BAD_PACKAGE), issue(pkg = ""))
        assertTrue(grants.created.isEmpty())
    }

    @Test
    fun aDatabaseFailureNeverProducesAGrant() = runTest {
        grants.failure = IllegalStateException("disk full")
        val result = issue()
        assertEquals(GrantIssuer.Result.StorageFailed, result)
        assertFalse(result is GrantIssuer.Result.Granted)
        assertTrue(events.recorded.isEmpty())
    }

    @Test
    fun ifTheStoreRefusesNoGrantIsIssued() = runTest {
        grants.storedId = 0 // e.g. the rule changed to RESTRICTED between the click and the insert
        assertEquals(GrantIssuer.Result.RefusedByStore, issue())
        assertTrue(events.recorded.isEmpty())
    }

    @Test
    fun aStatisticsFailureDoesNotRevokeAStoredGrant() = runTest {
        events.failure = IllegalStateException("stats db")
        assertTrue(issue() is GrantIssuer.Result.Granted)
    }
}
