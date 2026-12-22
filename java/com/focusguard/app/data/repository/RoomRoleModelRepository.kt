package com.focusguard.app.data.repository

import com.focusguard.app.data.local.FocusGuardDatabase
import com.focusguard.app.data.local.QuoteEntity
import com.focusguard.app.data.local.RoleModelEntity
import com.focusguard.app.data.local.RoleModelWithQuotesRelation
import com.focusguard.app.domain.model.Quote
import com.focusguard.app.domain.model.RoleModel
import com.focusguard.app.domain.model.RoleModelWithQuotes
import com.focusguard.app.domain.repository.ImageStore
import com.focusguard.app.domain.repository.RoleModelRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomRoleModelRepository(
    db: FocusGuardDatabase,
    private val images: ImageStore,
    private val now: () -> Long = System::currentTimeMillis,
) : RoleModelRepository {

    private val roleDao = db.roleModelDao()
    private val quoteDao = db.quoteDao()

    override fun observeAll(): Flow<List<RoleModelWithQuotes>> =
        roleDao.observeAllWithQuotes().map { list -> list.map { it.toDomain() } }

    override fun observe(id: Long): Flow<RoleModelWithQuotes?> =
        observeAll().map { list -> list.firstOrNull { it.roleModel.id == id } }

    override suspend fun getAll(): List<RoleModelWithQuotes> =
        roleDao.getAllWithQuotes().map { it.toDomain() }

    override suspend fun save(roleModel: RoleModel): Long {
        val ts = now()
        if (roleModel.id == 0L) {
            return roleDao.insert(
                RoleModelEntity(
                    name = roleModel.name.trim(),
                    imagePath = roleModel.imagePath,
                    field = roleModel.field.trim(),
                    description = roleModel.description.trim(),
                    createdAt = ts,
                    updatedAt = ts,
                ),
            )
        }
        val existing = roleDao.getById(roleModel.id) ?: return roleModel.id
        if (existing.imagePath != roleModel.imagePath) images.delete(existing.imagePath)
        roleDao.update(
            existing.copy(
                name = roleModel.name.trim(),
                imagePath = roleModel.imagePath,
                field = roleModel.field.trim(),
                description = roleModel.description.trim(),
                updatedAt = ts,
            ),
        )
        return roleModel.id
    }

    override suspend fun delete(id: Long) {
        roleDao.getById(id)?.imagePath?.let { images.delete(it) }
        roleDao.delete(id) // quotes are removed by the FOREIGN KEY ... ON DELETE CASCADE
    }

    override suspend fun addQuote(roleModelId: Long, text: String, source: String): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return 0L
        return quoteDao.insert(
            QuoteEntity(
                roleModelId = roleModelId,
                text = clean,
                source = source.trim(),
                isFavorite = false,
                createdAt = now(),
            ),
        )
    }

    override suspend fun updateQuote(id: Long, text: String, source: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        quoteDao.updateContent(id, clean, source.trim())
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        quoteDao.setFavorite(id, favorite)
    }

    override suspend fun deleteQuote(id: Long) {
        quoteDao.delete(id)
    }

    override suspend fun deleteAllImages() {
        withContext(Dispatchers.IO) { images.deleteAll() }
    }
}

private fun RoleModelWithQuotesRelation.toDomain() = RoleModelWithQuotes(
    roleModel = RoleModel(
        id = roleModel.id,
        name = roleModel.name,
        imagePath = roleModel.imagePath,
        field = roleModel.field,
        description = roleModel.description,
    ),
    quotes = quotes.sortedBy { it.id }.map {
        Quote(
            id = it.id,
            roleModelId = it.roleModelId,
            text = it.text,
            source = it.source,
            isFavorite = it.isFavorite,
        )
    },
)
