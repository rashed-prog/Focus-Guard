package com.focusguard.app.feature.onboarding

import com.focusguard.app.domain.model.ProfileItemKind

enum class OnboardingStep {
    WELCOME,
    PROFILE,
    GOALS,
    HABITS;

    fun next(): OnboardingStep? = entries.getOrNull(ordinal + 1)
    fun previous(): OnboardingStep? = entries.getOrNull(ordinal - 1)
}

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val name: String = "",
    val nickname: String = "",
    val ageText: String = "",
    val occupation: String = "",
    val motivation: String = "",
    val lists: Map<ProfileItemKind, List<String>> = emptyMap(),
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val finished: Boolean = false,
) {
    fun list(kind: ProfileItemKind): List<String> = lists[kind].orEmpty()
}
