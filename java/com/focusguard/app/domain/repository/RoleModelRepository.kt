package com.focusguard.app.domain.repository

import com.focusguard.app.domain.model.RoleModel
import com.focusguard.app.domain.model.RoleModelWithQuotes
import kotlinx.coroutines.flow.Flow

interface RoleModelRepository {
    fun observeAll(): Flow<List<RoleModelWithQuotes>>
    fun observe(id: Long): Flow<RoleModelWithQuotes?>
    suspend fun getAll(): List<RoleModelWithQuotes>

    /** Inserts when [RoleModel.id] is 0, otherwise updates. Returns the id. */
    suspend fun save(roleModel: RoleModel): Long

    /** Deletes the role model, its quotes (cascade) and its image file. */
    suspend fun delete(id: Long)

    suspend fun addQuote(roleModelId: Long, text: String, source: String): Long
    suspend fun updateQuote(id: Long, text: String, source: String)
    suspend fun setFavorite(id: Long, favorite: Boolean)
    suspend fun deleteQuote(id: Long)

    suspend fun deleteAllImages()
}

/** Stores role-model images inside the app's private storage. */
interface ImageStore {
    /** Copies/downscales the picked image; returns an absolute path or null on failure. */
    suspend fun import(uri: String): String?
    fun delete(path: String?)
    fun deleteAll()
}
