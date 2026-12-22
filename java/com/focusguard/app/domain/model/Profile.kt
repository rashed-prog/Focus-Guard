package com.focusguard.app.domain.model

data class Profile(
    val name: String,
    val nickname: String,
    val age: Int?,
    val occupation: String,
    val motivation: String,
) {
    /** Name shown in greetings: nickname if given, otherwise the real name. */
    val displayName: String
        get() = nickname.ifBlank { name }
}
