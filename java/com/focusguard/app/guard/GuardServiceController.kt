package com.focusguard.app.guard

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.focusguard.app.domain.repository.UserPrefsRepository
import kotlinx.coroutines.flow.first

enum class EnableResult { STARTED, MISSING_PERMISSIONS }

/** Single entry point for turning the guard on/off (UI, boot receiver). */
class GuardServiceController(
    private val context: Context,
    private val prefs: UserPrefsRepository,
    private val permissions: PermissionChecker,
) {
    private fun serviceIntent() = Intent(context, GuardService::class.java)

    suspend fun enable(): EnableResult {
        if (!permissions.snapshot().coreGranted) return EnableResult.MISSING_PERMISSIONS
        prefs.setGuardEnabled(true)
        ContextCompat.startForegroundService(context, serviceIntent())
        return EnableResult.STARTED
    }

    suspend fun disable() {
        prefs.setGuardEnabled(false)
        context.stopService(serviceIntent())
    }

    /** Used after reboot/app update: restore the guard only if the user had it on and permissions still hold. */
    suspend fun startIfEnabled() {
        if (GuardRuntime.running.value) return
        if (prefs.guardEnabled.first() && permissions.snapshot().coreGranted) {
            ContextCompat.startForegroundService(context, serviceIntent())
        }
    }
}
