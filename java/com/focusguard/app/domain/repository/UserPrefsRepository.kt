package com.focusguard.app.domain.repository

import kotlinx.coroutines.flow.Flow

interface UserPrefsRepository {
    val onboardingCompleted: Flow<Boolean>
    val guardEnabled: Flow<Boolean>
    val guardDisclosureAccepted: Flow<Boolean>
    val lastQuoteId: Flow<Long?>

    suspend fun setOnboardingCompleted(value: Boolean)
    suspend fun setGuardEnabled(value: Boolean)
    suspend fun setGuardDisclosureAccepted(value: Boolean)
    suspend fun setLastQuoteId(id: Long)
    suspend fun clear()
}
