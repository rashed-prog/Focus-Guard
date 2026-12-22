package com.focusguard.app.guard

import com.focusguard.app.domain.model.AccessGrant
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.repository.AccessGrantRepository
import com.focusguard.app.domain.repository.GuardEventRepository
import com.focusguard.app.domain.rules.AccessRuleEngine
import com.focusguard.app.domain.rules.GrantValidator
import kotlinx.coroutines.CancellationException

/**
 * Turns a user's request ("education, learn Python, 30 min") into a stored grant, or refuses.
 * Pure Kotlin on top of repository interfaces, so the whole policy is unit-testable.
 * A grant exists only if validation passes AND the repository confirms it stored it.
 */
class GrantIssuer(
    private val grants: AccessGrantRepository,
    private val events: GuardEventRepository,
) {
    sealed interface Result {
        data class Granted(val grant: AccessGrant) : Result
        data class Rejected(val reason: GrantValidator.Verdict) : Result

        /** Validation passed but the repository refused (e.g. the rule changed in the meantime). */
        data object RefusedByStore : Result

        /** The database failed: nothing was granted. */
        data object StorageFailed : Result
    }

    suspend fun issue(
        packageName: String,
        purpose: AccessPurpose,
        goal: String,
        minutes: Int,
        ruleMode: AppAccessMode?,
        now: Long,
    ): Result {
        val verdict = GrantValidator.validateRequest(packageName, purpose, goal, minutes, ruleMode)
        if (verdict != GrantValidator.Verdict.VALID) return Result.Rejected(verdict)
        val grant = AccessRuleEngine.createGrant(packageName, purpose, goal, minutes, now)
            ?: return Result.Rejected(GrantValidator.Verdict.BAD_DURATION)

        val id = try {
            grants.create(grant)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.StorageFailed
        }
        if (id == 0L) return Result.RefusedByStore

        // Statistics are best-effort: a failure here must not revoke or block a stored grant.
        try {
            events.record(packageName, GuardEventType.GRANTED, now)
        } catch (e: CancellationException) {
            throw e
        } catch (ignored: Exception) {
        }
        return Result.Granted(grant)
    }
}
