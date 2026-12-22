package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.repository.ProfileRepository
import com.focusguard.app.domain.repository.RoleModelRepository
import com.focusguard.app.domain.repository.UserPrefsRepository

/**
 * "Delete everything": database rows (all tables), role-model image files and preferences.
 * Stopping the guard service is the caller's job (it is an Android component).
 */
class WipeAllDataUseCase(
    private val profileRepository: ProfileRepository,
    private val roleModels: RoleModelRepository,
    private val prefs: UserPrefsRepository,
) {
    suspend operator fun invoke() {
        profileRepository.deleteAllData()
        roleModels.deleteAllImages()
        prefs.clear()
    }
}
