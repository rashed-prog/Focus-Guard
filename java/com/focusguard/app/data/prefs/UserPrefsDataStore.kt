package com.focusguard.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.focusguard.app.domain.repository.UserPrefsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

class DataStoreUserPrefsRepository(
    private val store: DataStore<Preferences>,
) : UserPrefsRepository {

    private val onboardingKey = booleanPreferencesKey("onboarding_completed")
    private val guardEnabledKey = booleanPreferencesKey("guard_enabled")
    private val disclosureKey = booleanPreferencesKey("guard_disclosure_accepted")
    private val lastQuoteKey = longPreferencesKey("last_quote_id")

    private val data: Flow<Preferences> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    override val onboardingCompleted: Flow<Boolean> = data.map { it[onboardingKey] ?: false }
    override val guardEnabled: Flow<Boolean> = data.map { it[guardEnabledKey] ?: false }
    override val guardDisclosureAccepted: Flow<Boolean> = data.map { it[disclosureKey] ?: false }
    override val lastQuoteId: Flow<Long?> = data.map { it[lastQuoteKey] }

    override suspend fun setOnboardingCompleted(value: Boolean) {
        store.edit { it[onboardingKey] = value }
    }

    override suspend fun setGuardEnabled(value: Boolean) {
        store.edit { it[guardEnabledKey] = value }
    }

    override suspend fun setGuardDisclosureAccepted(value: Boolean) {
        store.edit { it[disclosureKey] = value }
    }

    override suspend fun setLastQuoteId(id: Long) {
        store.edit { it[lastQuoteKey] = id }
    }

    override suspend fun clear() {
        store.edit { it.clear() }
    }
}
