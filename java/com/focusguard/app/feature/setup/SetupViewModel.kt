package com.focusguard.app.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.repository.UserPrefsRepository
import com.focusguard.app.guard.EnableResult
import com.focusguard.app.guard.GuardRuntime
import com.focusguard.app.guard.GuardServiceController
import com.focusguard.app.guard.GuardStatus
import com.focusguard.app.guard.LatencyStats
import com.focusguard.app.guard.PermissionChecker
import com.focusguard.app.guard.PermissionSnapshot
import com.focusguard.app.guard.computeGuardStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SetupUiState(
    val permissions: PermissionSnapshot,
    val status: GuardStatus,
    val disclosureAccepted: Boolean,
    val missingPermissionsWarning: Boolean,
    /** Measured on this device; null until a guarded app has been opened with the guard on. */
    val latency: LatencyStats.Snapshot? = null,
)

class SetupViewModel(
    private val permissionChecker: PermissionChecker,
    private val controller: GuardServiceController,
    private val prefs: UserPrefsRepository,
) : ViewModel() {

    private val snapshot = MutableStateFlow(permissionChecker.snapshot())
    private val warning = MutableStateFlow(false)

    private val core = combine(
        snapshot,
        prefs.guardEnabled,
        GuardRuntime.running,
        prefs.guardDisclosureAccepted,
        warning,
    ) { perms, enabled, running, accepted, warn ->
        SetupUiState(
            permissions = perms,
            status = computeGuardStatus(enabled, running, perms.coreGranted),
            disclosureAccepted = accepted,
            missingPermissionsWarning = warn,
        )
    }

    val state: StateFlow<SetupUiState> = combine(core, GuardRuntime.latency) { base, latency ->
        base.copy(latency = latency)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SetupUiState(snapshot.value, GuardStatus.DISABLED, false, false),
    )

    /** Called every time the screen is resumed, e.g. after coming back from Android settings. */
    fun refresh() {
        snapshot.value = permissionChecker.snapshot()
    }

    fun acceptDisclosure() {
        viewModelScope.launch { prefs.setGuardDisclosureAccepted(true) }
    }

    fun enable() {
        viewModelScope.launch {
            refresh()
            warning.value = controller.enable() == EnableResult.MISSING_PERMISSIONS
        }
    }

    fun disable() {
        viewModelScope.launch {
            controller.disable()
            warning.value = false
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SetupViewModel(container.permissions, container.guardController, container.userPrefs) }
        }
    }
}
