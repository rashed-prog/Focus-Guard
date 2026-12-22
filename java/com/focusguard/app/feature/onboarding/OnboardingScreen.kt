package com.focusguard.app.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.FgTextField
import com.focusguard.app.core.ui.components.ItemListEditor
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.core.ui.components.StepHeader
import com.focusguard.app.core.ui.titleRes
import com.focusguard.app.domain.model.ProfileItemKind

@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.finished) { if (state.finished) onFinished() }
    BackHandler(enabled = state.step != OnboardingStep.WELCOME) { viewModel.back() }

    val isLastStep = state.step.next() == null
    val nextLabel = when {
        state.step == OnboardingStep.WELCOME -> R.string.onb_start
        isLastStep -> R.string.onb_finish
        else -> R.string.onb_next
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        LinearProgressIndicator(
            progress = { (state.step.ordinal + 1) / OnboardingStep.entries.size.toFloat() },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

        AnimatedContent(
            targetState = state.step,
            modifier = Modifier.weight(1f),
            label = "onboarding-step",
        ) { step ->
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                when (step) {
                    OnboardingStep.WELCOME -> WelcomeStep()
                    OnboardingStep.PROFILE -> ProfileStep(state, viewModel)
                    OnboardingStep.GOALS -> ListStep(
                        title = stringResource(R.string.step_goals_title),
                        subtitle = stringResource(R.string.step_goals_subtitle),
                        kinds = listOf(ProfileItemKind.LONG_TERM_GOAL, ProfileItemKind.SHORT_TERM_GOAL),
                        state = state,
                        viewModel = viewModel,
                    )
                    OnboardingStep.HABITS -> ListStep(
                        title = stringResource(R.string.step_habits_title),
                        subtitle = stringResource(R.string.step_habits_subtitle),
                        kinds = listOf(ProfileItemKind.HABIT_TO_REMOVE, ProfileItemKind.HABIT_TO_BUILD),
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
        }

        if (state.saveFailed) {
            Text(
                text = stringResource(R.string.onb_save_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.step != OnboardingStep.WELCOME) {
                SecondaryButton(
                    text = stringResource(R.string.onb_back),
                    onClick = { viewModel.back() },
                    modifier = Modifier.weight(1f),
                )
            }
            PrimaryButton(
                text = stringResource(nextLabel),
                onClick = { viewModel.next() },
                enabled = OnboardingValidator.canProceed(state) && !state.isSaving,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    StepHeader(
        title = stringResource(R.string.onb_welcome_title),
        subtitle = stringResource(R.string.onb_welcome_body),
    )
    Text(
        text = stringResource(R.string.onb_privacy_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onb_privacy_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ProfileStep(state: OnboardingUiState, vm: OnboardingViewModel) {
    StepHeader(
        title = stringResource(R.string.step_profile_title),
        subtitle = stringResource(R.string.step_profile_subtitle),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FgTextField(
            value = state.name,
            onValueChange = vm::onNameChange,
            label = stringResource(R.string.field_name),
            errorText = if (state.name.isNotEmpty() && !OnboardingValidator.isNameValid(state.name)) {
                stringResource(R.string.error_name)
            } else {
                null
            },
        )
        FgTextField(
            value = state.nickname,
            onValueChange = vm::onNicknameChange,
            label = stringResource(R.string.field_nickname),
        )
        FgTextField(
            value = state.ageText,
            onValueChange = vm::onAgeChange,
            label = stringResource(R.string.field_age),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            errorText = if (!OnboardingValidator.isAgeValid(state.ageText)) {
                stringResource(R.string.error_age)
            } else {
                null
            },
        )
        FgTextField(
            value = state.occupation,
            onValueChange = vm::onOccupationChange,
            label = stringResource(R.string.field_occupation),
        )
        FgTextField(
            value = state.motivation,
            onValueChange = vm::onMotivationChange,
            label = stringResource(R.string.field_motivation),
            singleLine = false,
        )
    }
}

@Composable
private fun ListStep(
    title: String,
    subtitle: String,
    kinds: List<ProfileItemKind>,
    state: OnboardingUiState,
    viewModel: OnboardingViewModel,
) {
    StepHeader(title = title, subtitle = subtitle)
    kinds.forEach { kind ->
        ItemListEditor(
            title = stringResource(kind.titleRes()),
            items = state.list(kind),
            onAdd = { viewModel.addItem(kind, it) },
            onRemove = { viewModel.removeItem(kind, it) },
        )
        Spacer(Modifier.height(24.dp))
    }
}
