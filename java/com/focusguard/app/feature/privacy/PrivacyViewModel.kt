package com.focusguard.app.feature.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.usecase.WipeAllDataUseCase
import com.focusguard.app.guard.GuardServiceController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PrivacyViewModel(
    private val wipeAllData: WipeAllDataUseCase,
    private val guardController: GuardServiceController,
) : ViewModel() {

    private val _wiped = MutableStateFlow(false)
    val wiped: StateFlow<Boolean> = _wiped.asStateFlow()

    fun deleteAll() {
        viewModelScope.launch {
            guardController.disable() // stop the service first so nothing keeps using the data
            wipeAllData()
            _wiped.value = true
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { PrivacyViewModel(container.wipeAllData, container.guardController) }
        }
    }
}
