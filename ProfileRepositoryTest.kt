package com.focusguard.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.repository.RoomProfileRepository
import com.focusguard.app.domain.model.Profile
import com.focusguard.app.domain.model.ProfileItem
import com.focusguard.app.domain.model.ProfileItemKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileRepositoryTest {

    private lateinit var db: FocusGuardDatabase
    private lateinit var repo: RoomProfileRepository

    private val profile = Profile(
        name = "Ali",
        nickname = "",
        age = 27,
        occupation = "Engineer",
        motivation = "Grow",
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, FocusGuardDatabase::class.java).build()
        repo = RoomProfileRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun saveOnboarding_thenReadBack() = runTest {
        repo.saveOnboarding(
            profile,
            listOf(
                ProfileItem(kind = ProfileItemKind.LONG_TERM_GOAL, text = "Goal A"),
                ProfileItem(kind = ProfileItemKind.HABIT_TO_REMOVE, text = "Doomscrolling"),
            ),
        )

        assertEquals(profile, repo.observeProfile().first())
        val items = repo.observeItems().first()
        assertEquals(2, items.size)
        assertEquals("Goal A", items.first { it.kind == ProfileItemKind.LONG_TERM_GOAL }.text)
    }

    @Test
    fun addEditDeleteItem() = runTest {
        repo.saveOnboarding(profile, emptyList())
        repo.addItem(ProfileItemKind.SHORT_TERM_GOAL, "  Read  ")

        val added = repo.observeItems().first().single()
        assertEquals("Read", added.text)

        repo.updateItem(added.id, "Read 20 pages")
        assertEquals("Read 20 pages", repo.observeItems().first().single().text)

        repo.deleteItem(added.id)
        assertTrue(repo.observeItems().first().isEmpty())
    }

    @Test
    fun blankTextIsIgnored() = runTest {
        repo.addItem(ProfileItemKind.LONG_TERM_GOAL, "   ")
        assertTrue(repo.observeItems().first().isEmpty())
    }

    @Test
    fun updateProfile_persists() = runTest {
        repo.saveOnboarding(profile, emptyList())
        repo.updateProfile(profile.copy(nickname = "A"))
        assertEquals("A", repo.observeProfile().first()?.nickname)
    }

    @Test
    fun deleteAllData_clearsEverything() = runTest {
        repo.saveOnboarding(profile, listOf(ProfileItem(kind = ProfileItemKind.LONG_TERM_GOAL, text = "G")))
        repo.deleteAllData()
        assertNull(repo.observeProfile().first())
        assertTrue(repo.observeItems().first().isEmpty())
    }
}
