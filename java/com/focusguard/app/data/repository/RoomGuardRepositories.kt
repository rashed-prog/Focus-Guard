package com.focusguard.app.data.repository

import androidx.room.withTransaction
import com.focusguard.app.data.local.AccessGrantEntity
import com.focusguard.app.data.local.AppRuleEntity
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.local.GuardEventEntity
import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.repository.AccessGrantRepository
import com.focusguard.app.domain.repository.AppRuleRepository
import com.focusguard.app.domain.rules.GrantValidator
import com.focusguard.app.domain.repository.GuardEventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAppRuleRepository(
    private val db: FocusGuardDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) : AppRuleRepository {

    override fun observeRules(): Flow<Map<String, AppAccessMode>> =
        db.appRuleDao().observeAll().map { rows -> rows.associate { it.packageName to it.mode } }

    override suspend fun setMode(packages: Set<String>, mode: AppAccessMode) {
        if (packages.isEmpty()) return
        val ts = now()
        db.withTransaction {
            db.appRuleDao().upsertAll(packages.map { AppRuleEntity(it, mode, ts) })
            if (mode != AppAccessMode.CONDITIONAL) {
                packages.forEach { db.accessGrantDao().deleteForPackage(it) }
            }
        }
    }
}

class RoomAccessGrantRepository(private val db: FocusGuardDatabase) : AccessGrantRepository {
    private val dao = db.accessGrantDao()

    override fun observeGrants(): Flow<List<AccessGrant>> =
        dao.observeAll().map { rows ->
            rows.map {
                AccessGrant(
                    id = it.id,
                    packageName = it.packageName,
                    purpose = it.purpose,
                    goalText = it.goalText,
                    grantedAt = it.grantedAt,
                    expiresAt = it.expiresAt,
                )
            }
        }

    /**
     * Last line of defence: the grant is validated against the app's CURRENT rule inside the same
     * transaction that stores it, so an invalid grant (entertainment, short goal, odd duration, or an
     * app that is not CONDITIONAL, in particular RESTRICTED) can never be persisted. Returns 0 then.
     * A database failure is not caught here: it propagates, and no grant exists.
     */
    override suspend fun create(grant: AccessGrant): Long = db.withTransaction {
        val mode = db.appRuleDao().get(grant.packageName)?.mode
        if (GrantValidator.validate(grant, mode) != GrantValidator.Verdict.VALID) {
            0L
        } else {
            dao.insert(
                AccessGrantEntity(
                    packageName = grant.packageName,
                    purpose = grant.purpose,
                    goalText = grant.goalText.trim(),
                    grantedAt = grant.grantedAt,
                    expiresAt = grant.expiresAt,
                ),
            )
        }
    }

    override suspend fun purgeExpired(before: Long) {
        dao.deleteExpiredBefore(before)
    }

    override suspend fun purgeLegacyEntertainment(): Int = dao.deleteByPurpose(AccessPurpose.ENTERTAINMENT)
}

class RoomGuardEventRepository(db: FocusGuardDatabase) : GuardEventRepository {
    private val dao = db.guardEventDao()

    override suspend fun record(packageName: String, type: GuardEventType, timestamp: Long) {
        dao.insert(GuardEventEntity(packageName = packageName, type = type, timestamp = timestamp))
    }

    override fun observeCount(type: GuardEventType, since: Long): Flow<Int> =
        dao.observeCount(type, since)
}
