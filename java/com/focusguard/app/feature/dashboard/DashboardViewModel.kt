package com.focusguard.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.model.ProfileItemKind
import com.focusguard.app.domain.repository.GuardEventRepository
import com.focusguard.app.domain.repository.ProfileRepository
import com.focusguard.app.domain.repository.AppRuleRepository
import com.focusguard.app.domain.repository.TaskRepository
import com.focusguard.app.domain.repository.UsageRepository
import com.focusguard.app.domain.repository.UserPrefsRepository
import com.focusguard.app.guard.GuardRuntime
import com.focusguard.app.guard.GuardStatus
import com.focusguard.app.guard.PermissionChecker
import com.focusguard.app.guard.computeGuardStatus
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val isLoading: Boolean = true,
    val displayName: String = "",
    val longTermGoals: List<String> = emptyList(),
    val status: GuardStatus = GuardStatus.DISABLED,
    val restrictedCount: Int = 0,
    val conditionalCount: Int = 0,
    val remainingTaskTitles: List<String> = emptyList(),
    val remainingTasks: Int = 0,
    val doneTasks: Int = 0,
    val stopsToday: Int = 0,
    val attemptsToday: Int = 0,
    /** null = no valid data (Usage Access missing). */
    val usageMillis: Long? = null,
)

private data class Basics(
    val displayName: String,
    val goals: List<String>,
    val restricted: Int,
    val conditional: Int,
)

private data class Activity(
    val remaining: List<String>,
    val remainingCount: Int,
    val done: Int,
    val stops: Int,
    val attempts: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    profiles: ProfileRepository,
    rules: AppRuleRepository,
    tasks: TaskRepository,
    events: GuardEventRepository,
    usage: UsageRepository,
    permissions: PermissionChecker,
    prefs: UserPrefsRepository,
) : ViewModel() {

    private val dayStart: Flow<Long> = flow {
        while (true) {
            emit(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
            delay(60_000)
        }
    }.distinctUntilChanged()

    private val permissionsFlow = flow {
        while (true) {
            emit(permissions.snapshot())
            delay(2_000)
        }
    }

    private val statusFlow: Flow<GuardStatus> =
        combine(prefs.guardEnabled, GuardRuntime.running, permissionsFlow) { enabled, running, perms ->
            computeGuardStatus(enabled, running, perms.coreGranted)
        }

    private val usageFlow: Flow<Long?> = rules.observeRules()
        .map { map -> map.filterValues { it != AppAccessMode.ALLOWED }.keys }
        .distinctUntilChanged()
        .flatMapLatest { packages ->
            flow<Long?> {
                while (true) {
                    emit(if (packages.isEmpty()) 0L else usage.todayForegroundMillis(packages))
                    delay(30_000)
                }
            }
        }

    private val basics = combine(profiles.observeProfile(), profiles.observeItems(), rules.observeRules()) { profile, items, ruleMap ->
        Basics(
            displayName = profile?.displayName.orEmpty(),
            goals = items.filter { it.kind == ProfileItemKind.LONG_TERM_GOAL }.map { it.text },
            restricted = ruleMap.values.count { it == AppAccessMode.RESTRICTED },
            conditional = ruleMap.values.count { it == AppAccessMode.CONDITIONAL },
        )
    }

    private val stopsFlow = dayStart.flatMapLatest { events.observeCount(GuardEventType.STOPPED, it) }
    private val attemptsFlow = dayStart.flatMapLatest { events.observeCount(GuardEventType.SHOWN, it) }

    private val activity = combine(tasks.observeToday(), stopsFlow, attemptsFlow) { todayTasks, stops, attempts ->
        val pending = todayTasks.filter { !it.isDone }
        Activity(
            remaining = pending.take(3).map { it.title },
            remainingCount = pending.size,
            done = todayTasks.size - pending.size,
            stops = stops,
            attempts = attempts,
        )
    }

    val state: StateFlow<DashboardUiState> = combine(basics, activity, statusFlow, usageFlow) { b, a, status, usageMs ->
        DashboardUiState(
            isLoading = false,
            displayName = b.displayName,
            longTermGoals = b.goals,
            status = status,
            restrictedCount = b.restricted,
            conditionalCount = b.conditional,
            remainingTaskTitles = a.remaining,
            remainingTasks = a.remainingCount,
            doneTasks = a.done,
            stopsToday = a.stops,
            attemptsToday = a.attempts,
            usageMillis = usageMs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DashboardViewModel(
                    profiles = container.profileRepository,
                    rules = container.appRules,
                    tasks = container.tasks,
                    events = container.guardEvents,
                    usage = container.usage,
                    permissions = container.permissions,
                    prefs = container.userPrefs,
                )
            }
        }
    }
}
