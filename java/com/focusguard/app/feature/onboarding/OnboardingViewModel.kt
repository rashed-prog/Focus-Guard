package com.focusguard.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.Profile
import com.focusguard.app.domain.model.ProfileItem
import com.focusguard.app.domain.model.ProfileItemKind
import com.focusguard.app.domain.repository.ProfileRepository
import com.focusguard.app.domain.repository.UserPrefsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val repository: ProfileRepository,
    private val prefs: UserPrefsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun onNameChange(value: String) = _state.update { it.copy(name = value) }
    fun onNicknameChange(value: String) = _state.update { it.copy(nickname = value) }
    fun onAgeChange(value: String) = _state.update { it.copy(ageText = value) }
    fun onOccupationChange(value: String) = _state.update { it.copy(occupation = value) }
    fun onMotivationChange(value: String) = _state.update { it.copy(motivation = value) }

    fun addItem(kind: ProfileItemKind, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _state.update { s -> s.copy(lists = s.lists + (kind to (s.list(kind) + clean).distinct())) }
    }

    fun removeItem(kind: ProfileItemKind, index: Int) {
        _state.update { s ->
            s.copy(lists = s.lists + (kind to s.list(kind).filterIndexed { i, _ -> i != index }))
        }
    }

    /** Returns true if it moved to a previous step. */
    fun back(): Boolean {
        val previous = _state.value.step.previous() ?: return false
        _state.update { it.copy(step = previous) }
        return true
    }

    fun next() {
        val current = _state.value
        if (current.isSaving || !OnboardingValidator.canProceed(current)) return
        val next = current.step.next()
        if (next != null) _state.update { it.copy(step = next) } else save()
    }

    private fun save() {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, saveFailed = false) }
            try {
                val profile = Profile(
                    name = s.name.trim(),
                    nickname = s.nickname.trim(),
                    age = OnboardingValidator.parseAge(s.ageText),
                    occupation = s.occupation.trim(),
                    motivation = s.motivation.trim(),
                )
                val items = ProfileItemKind.entries.flatMap { kind ->
                    s.list(kind).map { ProfileItem(kind = kind, text = it) }
                }
                repository.saveOnboarding(profile, items)
                prefs.setOnboardingCompleted(true)
                _state.update { it.copy(isSaving = false, finished = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { OnboardingViewModel(container.profileRepository, container.userPrefs) }
        }
    }
}
