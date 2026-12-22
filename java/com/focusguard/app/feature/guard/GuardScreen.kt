package com.focusguard.app.feature.guard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.FgTextField
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.rules.AccessRuleEngine
import com.focusguard.app.guard.GuardContent
import java.text.DateFormat
import java.util.Date
import java.util.Locale

enum class GuardStep { START, PURPOSE, GOAL, DURATION }

/** UI state of the conditional-access flow. Hoisted so the overlay's Back key can step backwards. */
@Stable
class GuardFlowState {
    var step by mutableStateOf(GuardStep.START)
    var purpose by mutableStateOf<AccessPurpose?>(null)
    var goal by mutableStateOf("")

    /** Returns true if Back was consumed by moving to the previous step. */
    fun back(): Boolean = when (step) {
        GuardStep.START -> false
        GuardStep.PURPOSE -> { step = GuardStep.START; true }
        GuardStep.GOAL -> { step = GuardStep.PURPOSE; true }
        GuardStep.DURATION -> { step = GuardStep.GOAL; true }
    }
}

/**
 * The stop screen. Stateless apart from [flow]; all decisions are made by the caller.
 * For RESTRICTED apps ([GuardContent.blocking]) there is no way forward, only "back to important work".
 */
@Composable
fun GuardScreen(
    content: GuardContent,
    flow: GuardFlowState,
    onGoHome: () -> Unit,
    onGrant: (purpose: AccessPurpose, goal: String, minutes: Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        AnimatedContent(
            targetState = flow.step,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "guard-step",
        ) { step ->
            when (step) {
                GuardStep.START -> StartStep(content, flow, onGoHome)
                GuardStep.PURPOSE -> PurposeStep(flow)
                GuardStep.GOAL -> GoalStep(flow)
                GuardStep.DURATION -> DurationStep(flow, onGrant)
            }
        }
    }
}

@Composable
private fun StartStep(content: GuardContent, flow: GuardFlowState, onGoHome: () -> Unit) {
    val accent = if (content.blocking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    val timeText = remember(content.nowMillis) {
        DateFormat.getTimeInstance(DateFormat.SHORT, Locale("fa", "IR")).format(Date(content.nowMillis))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = stringResource(if (content.blocking) R.string.guard_blocking_label else R.string.guard_conditional_label),
                style = MaterialTheme.typography.labelLarge,
                color = accent,
            )
            Text(
                text = stringResource(R.string.guard_question, content.appLabel),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            QuoteBlock(content, accent)
            GoalsBlock(content)
            TasksBlock(content)

            MutedText(stringResource(R.string.guard_time_now, timeText))
            Text(
                text = stringResource(R.string.guard_reflect),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = stringResource(R.string.guard_back_to_work),
            onClick = onGoHome,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!content.blocking) {
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(R.string.guard_continue),
                onClick = { flow.step = GuardStep.PURPOSE },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun QuoteBlock(content: GuardContent, accent: androidx.compose.ui.graphics.Color) {
    val quote = content.quote
    if (quote != null) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = quote.text,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.guard_quote_author, quote.author),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (quote.source.isNotBlank()) {
                    MutedText(stringResource(R.string.guard_quote_source, quote.source))
                }
            }
        }
    } else if (content.longTermGoals.isNotEmpty()) {
        // No quotes saved: remind the user of their own goal instead of inventing anything.
        Text(
            text = stringResource(R.string.guard_goal_reminder, content.longTermGoals.first()),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun GoalsBlock(content: GuardContent) {
    if (content.longTermGoals.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.guard_goals_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content.longTermGoals.take(3).forEach {
            Text(text = "• $it", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun TasksBlock(content: GuardContent) {
    val tasks = content.tasks ?: return // no tasks registered: show nothing rather than something made up
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.guard_tasks_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (tasks.remainingCount > 0) {
            Text(
                text = stringResource(R.string.guard_tasks_remaining, tasks.remainingCount, tasks.doneCount),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            tasks.remainingTitles.forEach {
                Text(text = "• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text(
                text = stringResource(R.string.guard_tasks_all_done),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun PurposeStep(flow: GuardFlowState) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.guard_purpose_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            // Only the grantable purposes are offered (education, work). Entertainment does not exist here.
            AccessPurpose.grantable.forEach { purpose ->
                PurposeOption(purpose.titleRes(), purpose.descRes()) { choose(flow, purpose) }
            }
        }
        SecondaryButton(
            text = stringResource(R.string.onb_back),
            onClick = { flow.back() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun choose(flow: GuardFlowState, purpose: AccessPurpose) {
    if (!purpose.isGrantable) return // defensive: never start a flow that cannot end in a grant
    flow.purpose = purpose
    flow.goal = ""
    flow.step = GuardStep.GOAL
}

private fun AccessPurpose.titleRes(): Int = when (this) {
    AccessPurpose.EDUCATION -> R.string.guard_purpose_education
    AccessPurpose.WORK -> R.string.guard_purpose_work
    AccessPurpose.ENTERTAINMENT -> error("not grantable")
}

private fun AccessPurpose.descRes(): Int = when (this) {
    AccessPurpose.EDUCATION -> R.string.guard_purpose_education_desc
    AccessPurpose.WORK -> R.string.guard_purpose_work_desc
    AccessPurpose.ENTERTAINMENT -> error("not grantable")
}

@Composable
private fun PurposeOption(titleRes: Int, descRes: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            MutedText(stringResource(descRes))
        }
    }
}

@Composable
private fun GoalStep(flow: GuardFlowState) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.guard_goal_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            MutedText(stringResource(R.string.guard_goal_hint))
            FgTextField(
                value = flow.goal,
                onValueChange = { flow.goal = it },
                label = stringResource(R.string.guard_goal_field),
            )
        }
        PrimaryButton(
            text = stringResource(R.string.guard_next),
            onClick = { flow.step = GuardStep.DURATION },
            enabled = AccessRuleEngine.isGoalValid(flow.purpose, flow.goal),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            text = stringResource(R.string.onb_back),
            onClick = { flow.back() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DurationStep(flow: GuardFlowState, onGrant: (AccessPurpose, String, Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(AccessRuleEngine.ALLOWED_DURATIONS_MINUTES.first()) }
    val purpose = flow.purpose

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.guard_duration_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccessRuleEngine.ALLOWED_DURATIONS_MINUTES.forEach { option ->
                    FilterChip(
                        selected = minutes == option,
                        onClick = { minutes = option },
                        label = { Text(stringResource(R.string.guard_duration_minutes, option)) },
                    )
                }
            }
            MutedText(stringResource(R.string.guard_duration_note))
        }
        PrimaryButton(
            text = stringResource(R.string.guard_start),
            onClick = { if (purpose != null) onGrant(purpose, flow.goal, minutes) },
            enabled = AccessRuleEngine.isGoalValid(purpose, flow.goal),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            text = stringResource(R.string.onb_back),
            onClick = { flow.back() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
