package com.focusguard.app.guard

import com.focusguard.app.domain.model.InstalledApp
import com.focusguard.app.domain.model.Profile
import com.focusguard.app.domain.model.ProfileItem
import com.focusguard.app.domain.model.ProfileItemKind
import com.focusguard.app.domain.model.RoleModel
import com.focusguard.app.domain.model.RoleModelWithQuotes
import com.focusguard.app.domain.model.Task
import com.focusguard.app.domain.repository.InstalledAppsProvider
import com.focusguard.app.domain.repository.ProfileRepository
import com.focusguard.app.domain.repository.RoleModelRepository
import com.focusguard.app.domain.repository.TaskRepository
import com.focusguard.app.domain.repository.UserPrefsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class FakeProfileRepository(goals: List<String>) : ProfileRepository {
    private val items = goals.map { ProfileItem(kind = ProfileItemKind.LONG_TERM_GOAL, text = it) }
    override fun observeProfile(): Flow<Profile?> = flowOf(null)
    override fun observeItems(): Flow<List<ProfileItem>> = flowOf(items)
    override suspend fun saveOnboarding(profile: Profile, items: List<ProfileItem>) = Unit
    override suspend fun updateProfile(profile: Profile) = Unit
    override suspend fun addItem(kind: ProfileItemKind, text: String) = Unit
    override suspend fun updateItem(id: Long, text: String) = Unit
    override suspend fun deleteItem(id: Long) = Unit
    override suspend fun deleteAllData() = Unit
}

class FakeRoleModelRepository(var all: List<RoleModelWithQuotes> = emptyList()) : RoleModelRepository {
    override fun observeAll(): Flow<List<RoleModelWithQuotes>> = flowOf(all)
    override fun observe(id: Long): Flow<RoleModelWithQuotes?> = flowOf(all.firstOrNull { it.roleModel.id == id })
    override suspend fun getAll(): List<RoleModelWithQuotes> = all
    override suspend fun save(roleModel: RoleModel): Long = roleModel.id
    override suspend fun delete(id: Long) = Unit
    override suspend fun addQuote(roleModelId: Long, text: String, source: String): Long = 0
    override suspend fun updateQuote(id: Long, text: String, source: String) = Unit
    override suspend fun setFavorite(id: Long, favorite: Boolean) = Unit
    override suspend fun deleteQuote(id: Long) = Unit
    override suspend fun deleteAllImages() = Unit
}

class FakeTaskRepository(var today: List<Task> = emptyList()) : TaskRepository {
    override fun observeToday(): Flow<List<Task>> = flowOf(today)
    override suspend fun getToday(): List<Task> = today
    override suspend fun save(task: Task): Long = task.id
    override suspend fun setDone(id: Long, done: Boolean) = Unit
    override suspend fun delete(id: Long) = Unit
}

class FakeAppsProvider(private val labels: Map<String, String> = emptyMap()) : InstalledAppsProvider {
    override suspend fun launchableApps(): List<InstalledApp> = emptyList()
    override fun labelOf(packageName: String): String = labels[packageName] ?: packageName
}

class FakeUserPrefs : UserPrefsRepository {
    val lastQuote = MutableStateFlow<Long?>(null)
    override val onboardingCompleted: Flow<Boolean> = flowOf(true)
    override val guardEnabled: Flow<Boolean> = flowOf(true)
    override val guardDisclosureAccepted: Flow<Boolean> = flowOf(true)
    override val lastQuoteId: Flow<Long?> = lastQuote
    override suspend fun setOnboardingCompleted(value: Boolean) = Unit
    override suspend fun setGuardEnabled(value: Boolean) = Unit
    override suspend fun setGuardDisclosureAccepted(value: Boolean) = Unit
    override suspend fun setLastQuoteId(id: Long) { lastQuote.value = id }
    override suspend fun clear() = Unit
}
