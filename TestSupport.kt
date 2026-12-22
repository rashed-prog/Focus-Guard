package com.focusguard.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.domain.repository.ImageStore
import com.focusguard.app.domain.repository.UserPrefsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

fun inMemoryDb(): FocusGuardDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), FocusGuardDatabase::class.java).build()

class FakeImageStore : ImageStore {
    val deleted = mutableListOf<String?>()
    override suspend fun import(uri: String): String = "/fake/$uri"
    override fun delete(path: String?) { deleted += path }
    override fun deleteAll() { deleted += "ALL" }
}

class FakePrefs : UserPrefsRepository {
    private val values = MutableStateFlow(mapOf<String, Any?>("onboarding" to true, "guard" to true))
    override val onboardingCompleted: Flow<Boolean> = values.map { it["onboarding"] == true }
    override val guardEnabled: Flow<Boolean> = values.map { it["guard"] == true }
    override val guardDisclosureAccepted: Flow<Boolean> = values.map { it["disclosure"] == true }
    override val lastQuoteId: Flow<Long?> = values.map { it["quote"] as Long? }
    override suspend fun setOnboardingCompleted(value: Boolean) { values.value += ("onboarding" to value) }
    override suspend fun setGuardEnabled(value: Boolean) { values.value += ("guard" to value) }
    override suspend fun setGuardDisclosureAccepted(value: Boolean) { values.value += ("disclosure" to value) }
    override suspend fun setLastQuoteId(id: Long) { values.value += ("quote" to id) }
    override suspend fun clear() { values.value = emptyMap() }
}
