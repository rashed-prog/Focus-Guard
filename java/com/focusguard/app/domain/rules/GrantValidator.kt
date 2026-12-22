package com.focusguard.app.domain.rules

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode

/**
 * Single source of truth for whether a conditional-access grant is valid. It is used by the UI, the
 * rule engine (also when READING stored grants), the grant issuer and the repository, so no layer
 * has to trust another one.
 */
object GrantValidator {
    val ALLOWED_DURATIONS_MINUTES: List<Int> = listOf(15, 30, 60)
    const val MIN_GOAL_LENGTH = 3

    enum class Verdict {
        VALID,
        BAD_PACKAGE,

        /** The app is ALLOWED, RESTRICTED or has no rule: only CONDITIONAL apps can receive a grant. */
        APP_NOT_CONDITIONAL,
        PURPOSE_NOT_ALLOWED,
        GOAL_TOO_SHORT,
        BAD_DURATION,
    }

    /** Validates a request to create a grant. [ruleMode] is the app's current rule (null = no rule). */
    fun validateRequest(
        packageName: String,
        purpose: AccessPurpose,
        goal: String,
        minutes: Int,
        ruleMode: AppAccessMode?,
    ): Verdict = when {
        packageName.isBlank() -> Verdict.BAD_PACKAGE
        ruleMode != AppAccessMode.CONDITIONAL -> Verdict.APP_NOT_CONDITIONAL
        !purpose.isGrantable -> Verdict.PURPOSE_NOT_ALLOWED
        goal.trim().length < MIN_GOAL_LENGTH -> Verdict.GOAL_TOO_SHORT
        minutes !in ALLOWED_DURATIONS_MINUTES -> Verdict.BAD_DURATION
        else -> Verdict.VALID
    }

    /** Validates an existing grant (before storing it, or after reading it back from the database). */
    fun validate(grant: AccessGrant, ruleMode: AppAccessMode?): Verdict {
        val span = grant.expiresAt - grant.grantedAt
        val exactMinutes = span > 0 && span % MS_PER_MINUTE == 0L
        val minutes = if (exactMinutes) (span / MS_PER_MINUTE).toInt() else -1
        return validateRequest(grant.packageName, grant.purpose, grant.goalText, minutes, ruleMode)
    }

    private const val MS_PER_MINUTE = 60_000L
}
