package com.focusguard.app.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.FgCard
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.core.ui.theme.FgColors
import com.focusguard.app.feature.setup.statusTextRes
import com.focusguard.app.guard.GuardStatus

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onEditGoals: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenRoleModels: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Only real data is shown: every number below comes from the database or from Android itself.
    if (state.isLoading) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.dash_greeting, state.displayName),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        FgCard(title = stringResource(R.string.dash_guard_title)) {
            val active = state.status == GuardStatus.ACTIVE
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(
                    Modifier
                        .size(10.dp)
                        .background(if (active) FgColors.Success else MaterialTheme.colorScheme.error, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(statusTextRes(state.status)),
                    color = if (active) FgColors.Success else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (active) {
                SecondaryButton(
                    text = stringResource(R.string.dash_guard_manage),
                    onClick = onOpenSetup,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PrimaryButton(
                    text = stringResource(R.string.dash_guard_setup),
                    onClick = onOpenSetup,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        FgCard(title = stringResource(R.string.dash_stats_title)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCell(state.restrictedCount.toString(), stringResource(R.string.dash_stat_restricted), Modifier.weight(1f))
                StatCell(state.conditionalCount.toString(), stringResource(R.string.dash_stat_conditional), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCell(state.stopsToday.toString(), stringResource(R.string.dash_stat_stops), Modifier.weight(1f))
                StatCell(state.attemptsToday.toString(), stringResource(R.string.dash_stat_attempts), Modifier.weight(1f))
            }
            if (state.restrictedCount + state.conditionalCount > 0) {
                MutedText(stringResource(R.string.dash_usage_title))
                val usage = state.usageMillis
                Text(
                    text = if (usage == null) {
                        stringResource(R.string.dash_usage_no_permission)
                    } else {
                        formatDuration(usage)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        FgCard(title = stringResource(R.string.dash_tasks_title)) {
            if (state.remainingTasks + state.doneTasks == 0) {
                MutedText(stringResource(R.string.dash_tasks_empty))
            } else {
                Text(
                    text = stringResource(R.string.dash_tasks_summary, state.remainingTasks, state.doneTasks),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                state.remainingTaskTitles.forEach { MutedText("• $it") }
            }
            SecondaryButton(
                text = stringResource(R.string.dash_nav_tasks),
                onClick = onOpenTasks,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        FgCard(title = stringResource(R.string.dash_goals_title)) {
            if (state.longTermGoals.isEmpty()) {
                MutedText(stringResource(R.string.dash_goals_empty))
            } else {
                state.longTermGoals.forEach {
                    Text(text = "• $it", color = MaterialTheme.colorScheme.onSurface)
                }
            }
            SecondaryButton(
                text = stringResource(R.string.dash_edit_goals),
                onClick = onEditGoals,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SecondaryButton(stringResource(R.string.dash_nav_apps), onOpenApps, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.dash_nav_rolemodels), onOpenRoleModels, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.dash_nav_privacy), onOpenPrivacy, Modifier.fillMaxWidth())
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        MutedText(label)
    }
}

@Composable
private fun formatDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000).toInt()
    return if (totalMinutes < 60) {
        stringResource(R.string.dash_usage_minutes, totalMinutes)
    } else {
        stringResource(R.string.dash_usage_hours_minutes, totalMinutes / 60, totalMinutes % 60)
    }
}
