package com.focusguard.app.feature.onboarding

import com.focusguard.app.core.util.Digits
import com.focusguard.app.domain.model.ProfileItemKind

/** Pure functions (no Android dependencies) so they can be unit-tested on the JVM. */
object OnboardingValidator {
    const val MIN_NAME_LENGTH = 2
    const val MIN_AGE = 5
    const val MAX_AGE = 120

    fun normalizeDigits(input: String): String = Digits.normalize(input)

    fun isNameValid(name: String): Boolean = name.trim().length >= MIN_NAME_LENGTH

    /** Returns null for blank or invalid input. */
    fun parseAge(text: String): Int? {
        val normalized = normalizeDigits(text.trim())
        if (normalized.isEmpty()) return null
        return normalized.toIntOrNull()?.takeIf { it in MIN_AGE..MAX_AGE }
    }

    /** Age is optional: blank is valid, non-blank must parse. */
    fun isAgeValid(text: String): Boolean = text.isBlank() || parseAge(text) != null

    fun canProceed(state: OnboardingUiState): Boolean = when (state.step) {
        OnboardingStep.WELCOME -> true
        OnboardingStep.PROFILE -> isNameValid(state.name) && isAgeValid(state.ageText)
        OnboardingStep.GOALS -> state.list(ProfileItemKind.LONG_TERM_GOAL).isNotEmpty()
        OnboardingStep.HABITS -> true
    }
}
