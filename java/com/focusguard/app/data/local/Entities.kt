package com.focusguard.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.focusguard.app.domain.model.ProfileItemKind

/** Single-row table (id is always [SINGLETON_ID]). */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val name: String,
    val nickname: String,
    val age: Int?,
    val occupation: String,
    val motivation: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(tableName = "profile_items")
data class ProfileItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: ProfileItemKind,
    val text: String,
    val createdAt: Long,
)
