package com.focusguard.app.domain.model

enum class AppAccessMode { ALLOWED, CONDITIONAL, RESTRICTED }

/**
 * Product policy: only EDUCATION and WORK can ever be granted. Entertainment (and anything else)
 * is not allowed for a CONDITIONAL app.
 *
 * [ENTERTAINMENT] stays in the enum ONLY so that rows written by an earlier build can still be read
 * from the database without crashing Room's enum conversion. It can never be granted: it is not
 * offered in the UI, [com.focusguard.app.domain.rules.AccessRuleEngine] refuses it, the repository
 * refuses to store it, and any such legacy rows are deleted at startup and ignored in decisions.
 */
enum class AccessPurpose {
    EDUCATION,
    WORK,
    ENTERTAINMENT;

    /**
     * True only for EDUCATION and WORK. This is a whitelist on purpose: ENTERTAINMENT, and any value
     * added to this enum in the future, can never be granted unless it is explicitly listed here.
     */
    val isGrantable: Boolean get() = this == EDUCATION || this == WORK

    companion object {
        /** The purposes offered in the UI, in display order. */
        val grantable: List<AccessPurpose> = entries.filter { it.isGrantable }
    }
}

enum class AppCategory { SOCIAL, VIDEO, GAME, PRODUCTIVITY, NEWS, OTHER }

data class InstalledApp(
    val packageName: String,
    val label: String,
    val category: AppCategory,
)

/** A time-boxed permission bound to one package, one purpose/goal and one time window. */
data class AccessGrant(
    val id: Long = 0,
    val packageName: String,
    val purpose: AccessPurpose,
    val goalText: String,
    val grantedAt: Long,
    val expiresAt: Long,
) {
    fun isActiveAt(now: Long): Boolean = now in grantedAt until expiresAt
}

enum class GuardEventType {
    /** The stop screen was displayed (an "attempt"). */
    SHOWN,

    /** The user chose to go back instead of entering (a "successful stop"). */
    STOPPED,

    /** The user got a conditional, time-boxed permission. */
    GRANTED,
}
