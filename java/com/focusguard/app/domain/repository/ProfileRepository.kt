package com.focusguard.app.domain.repository

import com.focusguard.app.domain.model.Profile
import com.focusguard.app.domain.model.ProfileItem
import com.focusguard.app.domain.model.ProfileItemKind
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun observeProfile(): Flow<Profile?>
    fun observeItems(): Flow<List<ProfileItem>>

    /** Saves profile + goals + habits atomically (used at the end of onboarding). */
    suspend fun saveOnboarding(profile: Profile, items: List<ProfileItem>)

    suspend fun updateProfile(profile: Profile)
    suspend fun addItem(kind: ProfileItemKind, text: String)
    suspend fun updateItem(id: Long, text: String)
    suspend fun deleteItem(id: Long)

    /** Clears every table of the app database (profile, role models, tasks, rules, stats...). */
    suspend fun deleteAllData()
}
