package com.focusguard.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.repository.RoomRoleModelRepository
import com.focusguard.app.domain.model.RoleModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoleModelRepositoryTest {

    private lateinit var db: FocusGuardDatabase
    private lateinit var images: FakeImageStore
    private lateinit var repo: RoomRoleModelRepository

    @Before
    fun setUp() {
        db = inMemoryDb()
        images = FakeImageStore()
        repo = RoomRoleModelRepository(db, images)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun saveRoleModelWithQuotes_thenReadBack() = runTest {
        val id = repo.save(RoleModel(name = " Ali ", field = "Science", description = "Desc"))
        repo.addQuote(id, "First quote", "Book A")
        repo.addQuote(id, "Second quote", "")

        val all = repo.getAll()
        assertEquals(1, all.size)
        assertEquals("Ali", all[0].roleModel.name)
        assertEquals(listOf("First quote", "Second quote"), all[0].quotes.map { it.text })
        assertEquals("Book A", all[0].quotes[0].source)
    }

    @Test
    fun editRoleModelAndQuotes() = runTest {
        val id = repo.save(RoleModel(name = "Ali"))
        val quoteId = repo.addQuote(id, "Old", "")

        repo.save(RoleModel(id = id, name = "Ali B", field = "Art"))
        repo.updateQuote(quoteId, "New", "Source")
        repo.setFavorite(quoteId, true)

        val rm = repo.observe(id).first()!!
        assertEquals("Ali B", rm.roleModel.name)
        assertEquals("Art", rm.roleModel.field)
        assertEquals("New", rm.quotes.single().text)
        assertEquals("Source", rm.quotes.single().source)
        assertTrue(rm.quotes.single().isFavorite)
    }

    @Test
    fun deletingRoleModelCascadesToItsQuotesAndRemovesImage() = runTest {
        val id = repo.save(RoleModel(name = "Ali", imagePath = "/img/a.jpg"))
        repo.addQuote(id, "Q", "")
        repo.delete(id)

        assertTrue(repo.getAll().isEmpty())
        assertTrue(images.deleted.contains("/img/a.jpg"))
        val orphanQuotes = db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM quotes").use {
            it.moveToFirst()
            it.getInt(0)
        }
        assertEquals(0, orphanQuotes)
    }

    @Test
    fun replacingTheImageDeletesTheOldFile() = runTest {
        val id = repo.save(RoleModel(name = "Ali", imagePath = "/img/old.jpg"))
        repo.save(RoleModel(id = id, name = "Ali", imagePath = "/img/new.jpg"))
        assertTrue(images.deleted.contains("/img/old.jpg"))
        assertFalse(images.deleted.contains("/img/new.jpg"))
    }

    @Test
    fun blankQuoteIsRejected() = runTest {
        val id = repo.save(RoleModel(name = "Ali"))
        assertEquals(0L, repo.addQuote(id, "   ", ""))
        assertTrue(repo.getAll().single().quotes.isEmpty())
    }

    @Test
    fun deleteQuoteKeepsTheRoleModel() = runTest {
        val id = repo.save(RoleModel(name = "Ali"))
        val q = repo.addQuote(id, "Q", "")
        repo.deleteQuote(q)
        assertEquals(1, repo.getAll().size)
        assertTrue(repo.getAll().single().quotes.isEmpty())
    }
}
