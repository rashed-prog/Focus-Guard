package com.focusguard.app

import android.content.Context
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.prefs.DataStoreUserPrefsRepository
import com.focusguard.app.data.prefs.userPrefsDataStore
import com.focusguard.app.data.repository.FileImageStore
import com.focusguard.app.data.repository.PackageManagerAppsProvider
import com.focusguard.app.data.repository.RoomAccessGrantRepository
import com.focusguard.app.data.repository.RoomAppRuleRepository
import com.focusguard.app.data.repository.RoomGuardEventRepository
import com.focusguard.app.data.repository.RoomProfileRepository
import com.focusguard.app.data.repository.RoomRoleModelRepository
import com.focusguard.app.data.repository.RoomTaskRepository
import com.focusguard.app.data.repository.UsageStatsUsageRepository
import com.focusguard.app.domain.repository.AccessGrantRepository
import com.focusguard.app.domain.repository.AppRuleRepository
import com.focusguard.app.domain.repository.GuardEventRepository
import com.focusguard.app.domain.repository.ImageStore
import com.focusguard.app.domain.repository.InstalledAppsProvider
import com.focusguard.app.domain.repository.ProfileRepository
import com.focusguard.app.domain.repository.RoleModelRepository
import com.focusguard.app.domain.repository.TaskRepository
import com.focusguard.app.domain.repository.UsageRepository
import com.focusguard.app.domain.repository.UserPrefsRepository
import com.focusguard.app.domain.usecase.WipeAllDataUseCase
import com.focusguard.app.guard.GrantIssuer
import com.focusguard.app.guard.GuardContentBuilder
import com.focusguard.app.guard.GuardServiceController
import com.focusguard.app.guard.PermissionChecker

/** Manual dependency container (no Hilt: fewer moving parts, easy to migrate later). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: FocusGuardDatabase by lazy { FocusGuardDatabase.create(appContext) }
    val userPrefs: UserPrefsRepository by lazy { DataStoreUserPrefsRepository(appContext.userPrefsDataStore) }

    val profileRepository: ProfileRepository by lazy { RoomProfileRepository(database) }
    val imageStore: ImageStore by lazy { FileImageStore(appContext) }
    val roleModels: RoleModelRepository by lazy { RoomRoleModelRepository(database, imageStore) }
    val tasks: TaskRepository by lazy { RoomTaskRepository(database) }
    val appRules: AppRuleRepository by lazy { RoomAppRuleRepository(database) }
    val accessGrants: AccessGrantRepository by lazy { RoomAccessGrantRepository(database) }
    val guardEvents: GuardEventRepository by lazy { RoomGuardEventRepository(database) }

    val installedApps: InstalledAppsProvider by lazy { PackageManagerAppsProvider(appContext) }
    val permissions: PermissionChecker by lazy { PermissionChecker(appContext) }
    val usage: UsageRepository by lazy { UsageStatsUsageRepository(appContext, permissions) }

    val guardController: GuardServiceController by lazy {
        GuardServiceController(appContext, userPrefs, permissions)
    }
    val grantIssuer: GrantIssuer by lazy { GrantIssuer(accessGrants, guardEvents) }
    val guardContentBuilder: GuardContentBuilder by lazy {
        GuardContentBuilder(profileRepository, roleModels, tasks, installedApps, userPrefs)
    }

    val wipeAllData: WipeAllDataUseCase by lazy {
        WipeAllDataUseCase(profileRepository, roleModels, userPrefs)
    }
}
