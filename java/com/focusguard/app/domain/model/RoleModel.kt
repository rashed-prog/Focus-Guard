package com.focusguard.app.domain.model

data class RoleModel(
    val id: Long = 0,
    val name: String,
    val imagePath: String? = null,
    val field: String = "",
    val description: String = "",
)

/** Quotes are always typed in by the user; the app never ships or attributes quotes itself. */
data class Quote(
    val id: Long = 0,
    val roleModelId: Long,
    val text: String,
    val source: String = "",
    val isFavorite: Boolean = false,
)

data class RoleModelWithQuotes(
    val roleModel: RoleModel,
    val quotes: List<Quote>,
)
