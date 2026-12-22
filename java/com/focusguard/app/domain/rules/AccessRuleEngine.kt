package com.focusguard.app.domain.rules

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode

sealed interface AccessDecision {
    /** No stop screen. */
    data object Allow : AccessDecision

    /** Conditional app with a valid grant: allowed until [AccessGrant.expiresAt]. */
    data class AllowWithGrant(val grant: AccessGrant) : AccessDecision

    /** RESTRICTED: stop screen without any way to continue. */
    data object Block : AccessDecision

    /** CONDITIONAL without a valid grant: the user must pick a purpose, goal and duration. */
    data object RequirePurpose : AccessDecision

    val needsGuard: Boolean get() = this is Block || this is RequirePurpose
}

/**
 * Pure, user-driven rules. It never infers intent from an app's name: a package without an explicit
 * user rule is ALLOWED, and RESTRICTED apps can never receive a grant.
 */
object AccessRuleEngine {
    val ALLOWED_DURATIONS_MINUTES: List<Int> get() = GrantValidator.ALLOWED_DURATIONS_MINUTES
    const val MIN_GOAL_LENGTH = GrantValidator.MIN_GOAL_LENGTH

    fun decide(
        packageName: String,
        rules: Map<String, AppAccessMode>,
        grants: List<AccessGrant>,
        now: Long,
    ): AccessDecision = when (rules[packageName] ?: AppAccessMode.ALLOWED) {
        AppAccessMode.ALLOWED -> AccessDecision.Allow
        AppAccessMode.RESTRICTED -> AccessDecision.Block
        AppAccessMode.CONDITIONAL -> {
            // A stored grant only counts if it is still valid by today's policy (legacy entertainment
            // grants, short goals or odd durations from an older build or a damaged database are void).
            val active = grants
                .filter {
                    it.packageName == packageName &&
                        it.isActiveAt(now) &&
                        GrantValidator.validate(it, AppAccessMode.CONDITIONAL) == GrantValidator.Verdict.VALID
                }
                .maxByOrNull { it.expiresAt }
            if (active != null) AccessDecision.AllowWithGrant(active) else AccessDecision.RequirePurpose
        }
    }

    /** UI helper: EDUCATION/WORK with a goal of at least [MIN_GOAL_LENGTH] characters (after trimming). */
    fun isGoalValid(purpose: AccessPurpose?, goal: String): Boolean =
        purpose != null && purpose.isGrantable && goal.trim().length >= MIN_GOAL_LENGTH

    /**
     * Builds a grant for a CONDITIONAL app (the caller must already have checked the app's rule; the
     * grant issuer and the repository do). Returns null for anything that must not be granted:
     * entertainment, a goal shorter than 3 characters, or a duration other than 15/30/60 minutes.
     */
    fun createGrant(
        packageName: String,
        purpose: AccessPurpose,
        goal: String,
        minutes: Int,
        now: Long,
    ): AccessGrant? {
        val verdict = GrantValidator.validateRequest(packageName, purpose, goal, minutes, AppAccessMode.CONDITIONAL)
        if (verdict != GrantValidator.Verdict.VALID) return null
        return AccessGrant(
            packageName = packageName,
            purpose = purpose,
            goalText = goal.trim(),
            grantedAt = now,
            expiresAt = now + minutes * 60_000L,
        )
    }
}
