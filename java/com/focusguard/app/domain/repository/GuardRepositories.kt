package com.focusguard.app.domain.repository

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.model.InstalledApp
import kotlinx.coroutines.flow.Flow

interface AppRuleRepository {
    /** Packages without an entry are treated as ALLOWED by the rule engine. */
    fun observeRules(): Flow<Map<String, AppAccessMode>>

    /** Sets the mode. Moving a package away from CONDITIONAL also deletes its grants. */
    suspend fun setMode(packages: Set<String>, mode: AppAccessMode)
}

interface AccessGrantRepository {
    fun observeGrants(): Flow<List<AccessGrant>>
    /** Stores the grant. Returns 0 (and stores nothing) for a purpose that is not grantable. */
    suspend fun create(grant: AccessGrant): Long
    suspend fun purgeExpired(before: Long)

    /** Deletes ENTERTAINMENT grants left behind by an older build. Returns how many were removed. */
    suspend fun purgeLegacyEntertainment(): Int
}

interface GuardEventRepository {
    suspend fun record(packageName: String, type: GuardEventType, timestamp: Long)
    fun observeCount(type: GuardEventType, since: Long): Flow<Int>
}

/** Launchable apps visible through the allowed Package Visibility mechanism (<queries>). */
interface InstalledAppsProvider {
    suspend fun launchableApps(): List<InstalledApp>
    fun labelOf(packageName: String): String
}

interface UsageRepository {
    /** Total foreground time today for [packages]; null when Usage Access is not granted. */
    suspend fun todayForegroundMillis(packages: Set<String>): Long?
}
