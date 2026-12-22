package com.focusguard.app.data.repository

import android.app.usage.UsageStatsManager
import android.content.Context
import com.focusguard.app.domain.repository.UsageRepository
import com.focusguard.app.guard.PermissionChecker
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsageStatsUsageRepository(
    context: Context,
    private val permissions: PermissionChecker,
) : UsageRepository {

    private val usm = context.getSystemService(UsageStatsManager::class.java)

    override suspend fun todayForegroundMillis(packages: Set<String>): Long? = withContext(Dispatchers.IO) {
        if (!permissions.hasUsageAccess()) return@withContext null
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val stats = usm.queryAndAggregateUsageStats(start, System.currentTimeMillis())
        packages.sumOf { stats[it]?.totalTimeInForeground ?: 0L }
    }
}
