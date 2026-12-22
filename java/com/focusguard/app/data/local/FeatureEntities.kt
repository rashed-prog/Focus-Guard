package com.focusguard.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.model.TaskPriority

@Entity(tableName = "role_models")
data class RoleModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val imagePath: String?,
    val field: String,
    val description: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "quotes",
    foreignKeys = [
        ForeignKey(
            entity = RoleModelEntity::class,
            parentColumns = ["id"],
            childColumns = ["roleModelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("roleModelId")],
)
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roleModelId: Long,
    val text: String,
    val source: String,
    val isFavorite: Boolean,
    val createdAt: Long,
)

/** One role model with all of its quotes (one-to-many). */
data class RoleModelWithQuotesRelation(
    @Embedded val roleModel: RoleModelEntity,
    @Relation(parentColumn = "id", entityColumn = "roleModelId")
    val quotes: List<QuoteEntity>,
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val estimatedMinutes: Int?,
    val dueEpochDay: Long,
    val isDone: Boolean,
    val doneAt: Long?,
    val createdAt: Long,
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val mode: AppAccessMode,
    val updatedAt: Long,
)

@Entity(tableName = "access_grants")
data class AccessGrantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val purpose: AccessPurpose,
    val goalText: String,
    val grantedAt: Long,
    val expiresAt: Long,
)

@Entity(tableName = "guard_events")
data class GuardEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val type: GuardEventType,
    val timestamp: Long,
)
