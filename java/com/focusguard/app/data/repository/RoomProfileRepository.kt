package com.focusguard.app.data.repository

import androidx.room.withTransaction
import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.local.ProfileEntity
import com.focusguard.app.data.local.ProfileItemEntity
import com.focusguard.app.domain.model.Profile
import com.focusguard.app.domain.model.ProfileItem
import com.focusguard.app.domain.model.ProfileItemKind
import com.focusguard.app.domain.repository.ProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomProfileRepository(
    private val db: FocusGuardDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) : ProfileRepository {

    private val profileDao = db.profileDao()
    private val itemDao = db.profileItemDao()

    override fun observeProfile(): Flow<Profile?> =
        profileDao.observe().map { it?.toDomain() }

    override fun observeItems(): Flow<List<ProfileItem>> =
        itemDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveOnboarding(profile: Profile, items: List<ProfileItem>) {
        val ts = now()
        db.withTransaction {
            profileDao.upsert(profile.toEntity(createdAt = ts, updatedAt = ts))
            itemDao.clear()
            itemDao.insertAll(items.map { it.toEntity(ts) })
        }
    }

    override suspend fun updateProfile(profile: Profile) {
        val ts = now()
        val createdAt = profileDao.get()?.createdAt ?: ts
        profileDao.upsert(profile.toEntity(createdAt = createdAt, updatedAt = ts))
    }

    override suspend fun addItem(kind: ProfileItemKind, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        itemDao.insert(ProfileItemEntity(kind = kind, text = clean, createdAt = now()))
    }

    override suspend fun updateItem(id: Long, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        itemDao.updateText(id, clean)
    }

    override suspend fun deleteItem(id: Long) {
        itemDao.delete(id)
    }

    override suspend fun deleteAllData() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
    }
}

private fun ProfileEntity.toDomain() = Profile(
    name = name,
    nickname = nickname,
    age = age,
    occupation = occupation,
    motivation = motivation,
)

private fun Profile.toEntity(createdAt: Long, updatedAt: Long) = ProfileEntity(
    name = name,
    nickname = nickname,
    age = age,
    occupation = occupation,
    motivation = motivation,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun ProfileItemEntity.toDomain() = ProfileItem(id = id, kind = kind, text = text)

private fun ProfileItem.toEntity(createdAt: Long) =
    ProfileItemEntity(kind = kind, text = text, createdAt = createdAt)
