package com.focusguard.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusguard.app.data.local.AccessGrantEntity
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.repository.RoomAccessGrantRepository
import com.focusguard.app.data.repository.RoomAppRuleRepository
import com.focusguard.app.data.repository.RoomGuardEventRepository
import com.focusguard.app.data.repository.RoomProfileRepository
import com.focusguard.app.data.repository.RoomRoleModelRepository
import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.model.Profile
import com.focusguard.app.domain.model.RoleModel
import com.focusguard.app.domain.usecase.WipeAllDataUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuardRepositoriesTest {

    private lateinit var db: FocusGuardDatabase
    private lateinit var rules: RoomAppRuleRepository
    private lateinit var grants: RoomAccessGrantRepository
    private lateinit var events: RoomGuardEventRepository
    private val yt = "com.google.android.youtube"

    @Before
    fun setUp() {
        db = inMemoryDb()
        rules = RoomAppRuleRepository(db, now = { 1L })
        grants = RoomAccessGrantRepository(db)
        events = RoomGuardEventRepository(db)
    }

    @After
    fun tearDown() = db.close()

    /** A policy-valid grant by default: work, "learn python", 15 minutes. */
    private fun grant(
        pkg: String,
        purpose: AccessPurpose = AccessPurpose.WORK,
        goal: String = "learn python",
        from: Long = 1_000L,
        minutes: Int = 15,
    ) = AccessGrant(
        packageName = pkg,
        purpose = purpose,
        goalText = goal,
        grantedAt = from,
        expiresAt = from + minutes * 60_000L,
    )

    private suspend fun makeConditional(vararg packages: String) =
        rules.setMode(packages.toSet(), AppAccessMode.CONDITIONAL)

    @Test
    fun rulesPersistAndCanBeChangedByTheUser() = runTest {
        rules.setMode(setOf("a", "b"), AppAccessMode.RESTRICTED)
        rules.setMode(setOf("b"), AppAccessMode.ALLOWED)
        assertEquals(
            mapOf("a" to AppAccessMode.RESTRICTED, "b" to AppAccessMode.ALLOWED),
            rules.observeRules().first(),
        )
    }

    @Test
    fun leavingConditionalDeletesItsGrants() = runTest {
        makeConditional(yt)
        assertTrue(grants.create(grant(yt)) > 0)
        makeConditional(yt) // staying conditional keeps the grant
        assertEquals(1, grants.observeGrants().first().size)

        rules.setMode(setOf(yt), AppAccessMode.RESTRICTED)
        assertTrue(grants.observeGrants().first().isEmpty())
    }

    @Test
    fun expiredGrantsArePurged() = runTest {
        makeConditional("x")
        grants.create(grant("x")) // expires at 1_000 + 15 min = 901_000
        grants.purgeExpired(before = 900_000) // not older than the cut-off
        assertEquals(1, grants.observeGrants().first().size)
        grants.purgeExpired(before = 1_000_000)
        assertTrue(grants.observeGrants().first().isEmpty())
    }

    // ---- repository-level policy: no invalid grant can be stored ------------------------------

    @Test
    fun entertainmentGrantsAreNeverStored() = runTest {
        makeConditional("x")
        assertEquals(0L, grants.create(grant("x", AccessPurpose.ENTERTAINMENT)))
        assertTrue(grants.observeGrants().first().isEmpty())
        assertTrue(grants.create(grant("x", AccessPurpose.EDUCATION)) > 0)
    }

    @Test
    fun grantsAreOnlyStoredForConditionalApps() = runTest {
        assertEquals("no rule", 0L, grants.create(grant("a")))
        rules.setMode(setOf("a"), AppAccessMode.ALLOWED)
        assertEquals("allowed", 0L, grants.create(grant("a")))
        rules.setMode(setOf("a"), AppAccessMode.RESTRICTED)
        assertEquals("restricted", 0L, grants.create(grant("a")))
        assertTrue(grants.observeGrants().first().isEmpty())

        rules.setMode(setOf("a"), AppAccessMode.CONDITIONAL)
        assertTrue(grants.create(grant("a")) > 0)
    }

    @Test
    fun invalidGoalsDurationsAndPackagesAreNotStored() = runTest {
        makeConditional("x")
        assertEquals(0L, grants.create(grant("x", goal = "ab")))
        assertEquals(0L, grants.create(grant("x", goal = "   ")))
        assertEquals(0L, grants.create(grant("x", minutes = 20)))
        assertEquals(0L, grants.create(grant("x", minutes = 0)))
        assertEquals(0L, grants.create(grant("x").copy(expiresAt = 1_000L + 15 * 60_000L + 1)))
        assertEquals(0L, grants.create(grant("  ")))
        assertTrue(grants.observeGrants().first().isEmpty())
    }

    @Test
    fun theStoredGoalIsTrimmed() = runTest {
        makeConditional("x")
        grants.create(grant("x", goal = "  Python tutorial  "))
        assertEquals("Python tutorial", grants.observeGrants().first().single().goalText)
    }

    @Test
    fun legacyEntertainmentRowsFromAnOlderBuildAreReadableAndPurged() = runTest {
        makeConditional("y")
        // Simulate a row written by the previous build (bypassing the repository's guard).
        db.accessGrantDao().insert(
            AccessGrantEntity(
                packageName = "x", purpose = AccessPurpose.ENTERTAINMENT, goalText = "fun", grantedAt = 10, expiresAt = 99,
            ),
        )
        grants.create(grant("y", AccessPurpose.WORK))
        assertEquals(2, grants.observeGrants().first().size) // enum value still readable: no crash

        assertEquals(1, grants.purgeLegacyEntertainment())
        val left = grants.observeGrants().first()
        assertEquals(listOf(AccessPurpose.WORK), left.map { it.purpose })
    }

    @Test
    fun eventCountersCountPerTypeSinceTimestamp() = runTest {
        events.record("a", GuardEventType.SHOWN, 100)
        events.record("a", GuardEventType.SHOWN, 200)
        events.record("a", GuardEventType.STOPPED, 200)
        events.record("a", GuardEventType.SHOWN, 50)

        assertEquals(2, events.observeCount(GuardEventType.SHOWN, since = 100).first())
        assertEquals(1, events.observeCount(GuardEventType.STOPPED, since = 100).first())
        assertEquals(0, events.observeCount(GuardEventType.GRANTED, since = 0).first())
    }

    @Test
    fun wipeAllDataRemovesEverything() = runTest {
        val images = FakeImageStore()
        val profileRepo = RoomProfileRepository(db)
        val roleRepo = RoomRoleModelRepository(db, images)
        val prefs = FakePrefs()

        profileRepo.saveOnboarding(Profile("Ali", "", null, "", ""), emptyList())
        roleRepo.addQuote(roleRepo.save(RoleModel(name = "R")), "Q", "")
        rules.setMode(setOf("a"), AppAccessMode.RESTRICTED)
        events.record("a", GuardEventType.SHOWN, 1)

        WipeAllDataUseCase(profileRepo, roleRepo, prefs).invoke()

        assertNull(profileRepo.observeProfile().first())
        assertTrue(roleRepo.getAll().isEmpty())
        assertTrue(rules.observeRules().first().isEmpty())
        assertEquals(0, events.observeCount(GuardEventType.SHOWN, 0).first())
        assertTrue(images.deleted.contains("ALL"))
        assertFalse(prefs.onboardingCompleted.first())
        assertFalse(prefs.guardEnabled.first())
    }
}
