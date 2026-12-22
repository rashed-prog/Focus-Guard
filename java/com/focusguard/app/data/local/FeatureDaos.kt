package com.focusguard.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.model.TaskPriority
import kotlinx.coroutines.flow.Flow

@Dao
interface RoleModelDao {
    @Transaction
    @Query("SELECT * FROM role_models ORDER BY name COLLATE NOCASE")
    fun observeAllWithQuotes(): Flow<List<RoleModelWithQuotesRelation>>

    @Transaction
    @Query("SELECT * FROM role_models")
    suspend fun getAllWithQuotes(): List<RoleModelWithQuotesRelation>

    @Query("SELECT * FROM role_models WHERE id = :id")
    suspend fun getById(id: Long): RoleModelEntity?

    @Insert
    suspend fun insert(entity: RoleModelEntity): Long

    @Update
    suspend fun update(entity: RoleModelEntity)

    @Query("DELETE FROM role_models WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface QuoteDao {
    @Insert
    suspend fun insert(entity: QuoteEntity): Long

    @Query("UPDATE quotes SET text = :text, source = :source WHERE id = :id")
    suspend fun updateContent(id: Long, text: String, source: String)

    @Query("UPDATE quotes SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM quotes WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface TaskDao {
    // Today's list = due today + unfinished older tasks + older tasks that were finished today.
    @Query(
        "SELECT * FROM tasks WHERE dueEpochDay = :today " +
            "OR (isDone = 0 AND dueEpochDay < :today) " +
            "OR (isDone = 1 AND doneAt >= :dayStartMs)",
    )
    fun observeToday(today: Long, dayStartMs: Long): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE dueEpochDay = :today " +
            "OR (isDone = 0 AND dueEpochDay < :today) " +
            "OR (isDone = 1 AND doneAt >= :dayStartMs)",
    )
    suspend fun getToday(today: Long, dayStartMs: Long): List<TaskEntity>

    @Insert
    suspend fun insert(entity: TaskEntity): Long

    @Query(
        "UPDATE tasks SET title = :title, description = :description, priority = :priority, " +
            "estimatedMinutes = :estimatedMinutes WHERE id = :id",
    )
    suspend fun updateDetails(
        id: Long,
        title: String,
        description: String,
        priority: TaskPriority,
        estimatedMinutes: Int?,
    )

    @Query("UPDATE tasks SET isDone = :done, doneAt = :doneAt WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean, doneAt: Long?)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules")
    fun observeAll(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName")
    suspend fun get(packageName: String): AppRuleEntity?

    @Upsert
    suspend fun upsertAll(entities: List<AppRuleEntity>)
}

@Dao
interface AccessGrantDao {
    @Query("SELECT * FROM access_grants")
    fun observeAll(): Flow<List<AccessGrantEntity>>

    @Insert
    suspend fun insert(entity: AccessGrantEntity): Long

    @Query("DELETE FROM access_grants WHERE packageName = :packageName")
    suspend fun deleteForPackage(packageName: String)

    @Query("DELETE FROM access_grants WHERE expiresAt < :before")
    suspend fun deleteExpiredBefore(before: Long)

    @Query("DELETE FROM access_grants WHERE purpose = :purpose")
    suspend fun deleteByPurpose(purpose: AccessPurpose): Int
}

@Dao
interface GuardEventDao {
    @Insert
    suspend fun insert(entity: GuardEventEntity): Long

    @Query("SELECT COUNT(*) FROM guard_events WHERE type = :type AND timestamp >= :since")
    fun observeCount(type: GuardEventType, since: Long): Flow<Int>
}
