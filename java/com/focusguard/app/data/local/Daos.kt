package com.focusguard.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(entity: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun clear()
}

@Dao
interface ProfileItemDao {
    @Query("SELECT * FROM profile_items ORDER BY id")
    fun observeAll(): Flow<List<ProfileItemEntity>>

    @Insert
    suspend fun insert(item: ProfileItemEntity): Long

    @Insert
    suspend fun insertAll(items: List<ProfileItemEntity>)

    @Query("UPDATE profile_items SET text = :text WHERE id = :id")
    suspend fun updateText(id: Long, text: String)

    @Query("DELETE FROM profile_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM profile_items")
    suspend fun clear()
}
