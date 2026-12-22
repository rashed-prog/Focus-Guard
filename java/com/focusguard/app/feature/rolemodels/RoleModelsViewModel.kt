package com.focusguard.app.feature.rolemodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.RoleModelWithQuotes
import com.focusguard.app.domain.repository.RoleModelRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class RoleModelsViewModel(repository: RoleModelRepository) : ViewModel() {

    /** null while loading. */
    val items: StateFlow<List<RoleModelWithQuotes>?> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { RoleModelsViewModel(container.roleModels) }
        }
    }
}
