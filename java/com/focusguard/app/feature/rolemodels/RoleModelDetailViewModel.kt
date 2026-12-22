package com.focusguard.app.feature.rolemodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.Quote
import com.focusguard.app.domain.model.RoleModel
import com.focusguard.app.domain.repository.ImageStore
import com.focusguard.app.domain.repository.RoleModelRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoleModelForm(
    val name: String = "",
    val field: String = "",
    val description: String = "",
    val imagePath: String? = null,
)

data class RoleModelDetailUiState(
    val loaded: Boolean = false,
    /** 0 until the role model has been saved once; quotes can only be added after that. */
    val id: Long = 0,
    val form: RoleModelForm = RoleModelForm(),
    val quotes: List<Quote> = emptyList(),
    val nameValid: Boolean = false,
    val deleted: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RoleModelDetailViewModel(
    private val repository: RoleModelRepository,
    private val images: ImageStore,
    initialId: Long,
) : ViewModel() {

    private val idFlow = MutableStateFlow(initialId)
    private val form = MutableStateFlow(RoleModelForm())
    private val loaded = MutableStateFlow(initialId == 0L)
    private val deleted = MutableStateFlow(false)

    /** Image file path stored in the database (what to restore/keep). */
    private var committedImage: String? = null

    /** Image imported during this edit session but not saved yet (deleted if never saved). */
    private var pendingImage: String? = null

    private val quotes = idFlow.flatMapLatest { id ->
        if (id == 0L) flowOf(emptyList()) else repository.observe(id).map { it?.quotes.orEmpty() }
    }

    val state: StateFlow<RoleModelDetailUiState> =
        combine(idFlow, form, quotes, loaded, deleted) { id, f, q, isLoaded, isDeleted ->
            RoleModelDetailUiState(
                loaded = isLoaded,
                id = id,
                form = f,
                quotes = q,
                nameValid = f.name.trim().length >= MIN_NAME_LENGTH,
                deleted = isDeleted,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoleModelDetailUiState())

    init {
        if (initialId != 0L) {
            viewModelScope.launch {
                val existing = repository.observe(initialId).first()
                if (existing != null) {
                    val rm = existing.roleModel
                    committedImage = rm.imagePath
                    form.value = RoleModelForm(rm.name, rm.field, rm.description, rm.imagePath)
                }
                loaded.value = true
            }
        }
    }

    fun onName(value: String) = form.update { it.copy(name = value) }
    fun onField(value: String) = form.update { it.copy(field = value) }
    fun onDescription(value: String) = form.update { it.copy(description = value) }

    fun onImagePicked(uri: String) {
        viewModelScope.launch {
            val path = images.import(uri) ?: return@launch
            discardPending()
            pendingImage = path
            form.update { it.copy(imagePath = path) }
        }
    }

    fun onImageRemoved() {
        discardPending()
        form.update { it.copy(imagePath = null) }
    }

    fun save() {
        val f = form.value
        if (f.name.trim().length < MIN_NAME_LENGTH) return
        viewModelScope.launch {
            val newId = repository.save(
                RoleModel(
                    id = idFlow.value,
                    name = f.name,
                    imagePath = f.imagePath,
                    field = f.field,
                    description = f.description,
                ),
            )
            committedImage = f.imagePath
            pendingImage = null
            idFlow.value = newId
        }
    }

    fun delete() {
        val id = idFlow.value
        viewModelScope.launch {
            if (id != 0L) repository.delete(id)
            pendingImage = null // role model (and its image) are gone; nothing left to discard
            deleted.value = true
        }
    }

    fun addQuote(text: String, source: String) {
        val id = idFlow.value
        if (id == 0L) return
        viewModelScope.launch { repository.addQuote(id, text, source) }
    }

    fun updateQuote(quoteId: Long, text: String, source: String) {
        viewModelScope.launch { repository.updateQuote(quoteId, text, source) }
    }

    fun toggleFavorite(quote: Quote) {
        viewModelScope.launch { repository.setFavorite(quote.id, !quote.isFavorite) }
    }

    fun deleteQuote(quoteId: Long) {
        viewModelScope.launch { repository.deleteQuote(quoteId) }
    }

    private fun discardPending() {
        pendingImage?.takeIf { it != committedImage }?.let { images.delete(it) }
        pendingImage = null
    }

    override fun onCleared() {
        discardPending()
        super.onCleared()
    }

    companion object {
        const val MIN_NAME_LENGTH = 2

        fun factory(container: AppContainer, id: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { RoleModelDetailViewModel(container.roleModels, container.imageStore, id) }
        }
    }
}
