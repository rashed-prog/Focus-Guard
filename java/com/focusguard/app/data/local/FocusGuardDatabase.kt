package com.focusguard.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProfileEntity::class,
        ProfileItemEntity::class,
        RoleModelEntity::class,
        QuoteEntity::class,
        TaskEntity::class,
        AppRuleEntity::class,
        AccessGrantEntity::class,
        GuardEventEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class FocusGuardDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun profileItemDao(): ProfileItemDao
    abstract fun roleModelDao(): RoleModelDao
    abstract fun quoteDao(): QuoteDao
    abstract fun taskDao(): TaskDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun accessGrantDao(): AccessGrantDao
    abstract fun guardEventDao(): GuardEventDao

    companion object {
        // No fallbackToDestructiveMigration on purpose: a schema change must never silently wipe user data.
        fun create(context: Context): FocusGuardDatabase =
            Room.databaseBuilder(context, FocusGuardDatabase::class.java, "focus_guard.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}

/**
 * v1 -> v2: adds role models/quotes, tasks, app rules, access grants and guard events.
 * Existing tables (profile, profile_items) are untouched. The SQL mirrors the schema Room
 * generates for the entities; it must be re-verified against app/schemas/2.json after the first build.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `role_models` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `imagePath` TEXT, `field` TEXT NOT NULL, `description` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quotes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`roleModelId` INTEGER NOT NULL, `text` TEXT NOT NULL, `source` TEXT NOT NULL, " +
                "`isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`roleModelId`) REFERENCES `role_models`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_quotes_roleModelId` ON `quotes` (`roleModelId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, `priority` TEXT NOT NULL, " +
                "`estimatedMinutes` INTEGER, `dueEpochDay` INTEGER NOT NULL, `isDone` INTEGER NOT NULL, " +
                "`doneAt` INTEGER, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `app_rules` (`packageName` TEXT NOT NULL, `mode` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`packageName`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `access_grants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`packageName` TEXT NOT NULL, `purpose` TEXT NOT NULL, `goalText` TEXT NOT NULL, " +
                "`grantedAt` INTEGER NOT NULL, `expiresAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `guard_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`packageName` TEXT NOT NULL, `type` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)",
        )
    }
}
