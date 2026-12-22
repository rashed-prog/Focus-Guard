package com.focusguard.app.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.focusguard.app.domain.model.AppCategory
import com.focusguard.app.domain.model.InstalledApp
import com.focusguard.app.domain.repository.InstalledAppsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lists launchable apps through the <queries> launcher-intent declaration in the manifest.
 * QUERY_ALL_PACKAGES is intentionally not used (Android 11+ Package Visibility).
 */
class PackageManagerAppsProvider(private val context: Context) : InstalledAppsProvider {

    private val pm: PackageManager = context.packageManager

    override suspend fun launchableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        queryLaunchers(intent)
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map {
                InstalledApp(
                    packageName = it.packageName,
                    label = it.applicationInfo.loadLabel(pm).toString(),
                    category = categoryOf(it.applicationInfo),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    override fun labelOf(packageName: String): String = try {
        pm.getApplicationLabel(appInfo(packageName)).toString()
    } catch (ignored: PackageManager.NameNotFoundException) {
        packageName
    }

    private fun queryLaunchers(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

    private fun appInfo(packageName: String): ApplicationInfo =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(packageName, 0)
        }

    private fun categoryOf(info: ApplicationInfo): AppCategory = when (info.category) {
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAME
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
        else -> AppCategory.OTHER
    }
}
