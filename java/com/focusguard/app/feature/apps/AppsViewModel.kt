package com.focusguard.app.feature.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.AppCategory
import com.focusguard.app.domain.model.InstalledApp
import com.focusguard.app.domain.repository.AppRuleRepository
import com.focusguard.app.domain.repository.InstalledAppsProvider
import com.focusguard.app.domain.rules.SuggestedApps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class AppsInputs(
    val query: String = "",
    val modeFilter: ModeFilter = ModeFilter.ALL,
    val category: AppCategory? = null,
    val selecting: Boolean = false,
    val selected: Set<String> = emptySet(),
)

data class AppsUiState(
    val loading: Boolean = true,
    val rows: List<AppRow> = emptyList(),
    val visible: List<AppRow> = emptyList(),
    val query: String = "",
    val modeFilter: ModeFilter = ModeFilter.ALL,
    val category: AppCategory? = null,
    val selecting: Boolean = false,
    val selected: Set<String> = emptySet(),
    /** Installed apps from the starter suggestions that still have no rule. */
    val pendingSuggestions: Map<String, AppAccessMode> = emptyMap(),
)

class AppsViewModel(
    private val provider: InstalledAppsProvider,
    private val rules: AppRuleRepository,
) : ViewModel() {

    private val apps = MutableStateFlow<List<InstalledApp>?>(null)
    private val inputs = MutableStateFlow(AppsInputs())

    val state: StateFlow<AppsUiState> = combine(apps, rules.observeRules(), inputs) { installed, ruleMap, i ->
        if (installed == null) {
            AppsUiState()
        } else {
            val rows = installed.map { AppRow(it, ruleMap[it.packageName]) }
            AppsUiState(
                loading = false,
                rows = rows,
                visible = rows.filtered(i.query, i.modeFilter, i.category),
                query = i.query,
                modeFilter = i.modeFilter,
                category = i.category,
                selecting = i.selecting,
                selected = i.selected,
                pendingSuggestions = SuggestedApps.modes.filter { (pkg, _) ->
                    installed.any { it.packageName == pkg } && ruleMap[pkg] == null
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    init {
        viewModelScope.launch { apps.value = provider.launchableApps() }
    }

    fun onQuery(value: String) = inputs.update { it.copy(query = value) }
    fun onModeFilter(value: ModeFilter) = inputs.update { it.copy(modeFilter = value) }
    fun onCategory(value: AppCategory?) = inputs.update { it.copy(category = value) }

    fun toggleSelecting() = inputs.update { it.copy(selecting = !it.selecting, selected = emptySet()) }

    fun toggleSelected(packageName: String) = inputs.update {
        val next = if (packageName in it.selected) it.selected - packageName else it.selected + packageName
        it.copy(selected = next)
    }

    fun setMode(packages: Set<String>, mode: AppAccessMode) {
        viewModelScope.launch { rules.setMode(packages, mode) }
        inputs.update { it.copy(selected = emptySet(), selecting = false) }
    }

    /** Only runs when the user taps "apply suggestions". */
    fun applySuggestions() {
        val pending = state.value.pendingSuggestions
        viewModelScope.launch {
            pending.entries.groupBy({ it.value }, { it.key }).forEach { (mode, packages) ->
                rules.setMode(packages.toSet(), mode)
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AppsViewModel(container.installedApps, container.appRules) }
        }
    }
}
