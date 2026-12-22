package com.focusguard.app.feature.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.ProfileItem
import com.focusguard.app.domain.model.ProfileItemKind
import com.focusguard.app.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GoalsViewModel(private val repository: ProfileRepository) : ViewModel() {

    val items: StateFlow<List<ProfileItem>> = repository.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(kind: ProfileItemKind, text: String) {
        viewModelScope.launch { repository.addItem(kind, text) }
    }

    fun update(id: Long, text: String) {
        viewModelScope.launch { repository.updateItem(id, text) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteItem(id) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { GoalsViewModel(container.profileRepository) }
        }
    }
}
