package com.focusguard.app.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.local.MIGRATION_1_2
import com.focusguard.app.data.local.QuoteEntity
import com.focusguard.app.data.local.RoleModelEntity
import com.focusguard.app.domain.model.ProfileItemKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Creates a real database file in the VERSION 1 shape (what the first build wrote), fills it with user
 * data, then opens it with the production Room database and MIGRATION_1_2. Room itself validates the
 * migrated schema against the entities when opening, so this also proves the hand-written SQL matches
 * what Room expects. Runs on a device/emulator.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migration-test.db"

    @Before
    fun clean() {
        context.deleteDatabase(name)
    }

    @After
    fun cleanUp() {
        context.deleteDatabase(name)
    }

    private fun createVersion1Database() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `profile` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                                "`nickname` TEXT NOT NULL, `age` INTEGER, `occupation` TEXT NOT NULL, " +
                                "`motivation` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                                "PRIMARY KEY(`id`))",
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `profile_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "`kind` TEXT NOT NULL, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                        )
                        db.execSQL("INSERT INTO profile VALUES (1, 'Ali', 'A', 27, 'Engineer', 'Grow', 100, 200)")
                        db.execSQL("INSERT INTO profile_items (kind, text, createdAt) VALUES ('LONG_TERM_GOAL', 'Goal A', 1)")
                        db.execSQL("INSERT INTO profile_items (kind, text, createdAt) VALUES ('HABIT_TO_REMOVE', 'Habit B', 2)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase // forces onCreate
        helper.close()
    }

    @Test
    fun version1UserDataSurvivesAndTheNewTablesWork() = runTest {
        createVersion1Database()

        val db = Room.databaseBuilder(context, FocusGuardDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2)
            .build()
        try {
            // Existing user data is intact.
            val profile = db.profileDao().get()!!
            assertEquals("Ali", profile.name)
            assertEquals("A", profile.nickname)
            assertEquals(27, profile.age)
            assertEquals(100L, profile.createdAt)
            val items = db.profileItemDao().observeAll().first()
            assertEquals(listOf("Goal A", "Habit B"), items.map { it.text })
            assertEquals(listOf(ProfileItemKind.LONG_TERM_GOAL, ProfileItemKind.HABIT_TO_REMOVE), items.map { it.kind })

            // The new tables exist and behave (including the foreign key cascade).
            val roleId = db.roleModelDao().insert(
                RoleModelEntity(name = "R", imagePath = null, field = "", description = "", createdAt = 1, updatedAt = 1),
            )
            db.quoteDao().insert(
                QuoteEntity(roleModelId = roleId, text = "q", source = "", isFavorite = false, createdAt = 1),
            )
            assertEquals(1, db.roleModelDao().getAllWithQuotes().single().quotes.size)
            db.roleModelDao().delete(roleId)
            assertTrue(db.roleModelDao().getAllWithQuotes().isEmpty())

            assertTrue(db.appRuleDao().observeAll().first().isEmpty())
            assertTrue(db.accessGrantDao().observeAll().first().isEmpty())
            assertEquals(0, db.guardEventDao().observeCount(com.focusguard.app.domain.model.GuardEventType.SHOWN, 0).first())
            assertTrue(db.taskDao().getToday(today = 1, dayStartMs = 0).isEmpty())
        } finally {
            db.close()
        }
    }
}
