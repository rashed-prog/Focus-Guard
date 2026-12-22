package com.focusguard.app.feature.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.AppIcon
import com.focusguard.app.core.ui.components.ChipRow
import com.focusguard.app.core.ui.components.FgCard
import com.focusguard.app.core.ui.components.FgTextField
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.ScreenHeader
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.core.ui.theme.FgColors
import com.focusguard.app.domain.model.AppAccessMode
import com.focusguard.app.domain.model.AppCategory

@Composable
private fun modeFilterLabel(filter: ModeFilter): String = stringResource(
    when (filter) {
        ModeFilter.ALL -> R.string.apps_filter_all
        ModeFilter.ALLOWED -> R.string.apps_filter_allowed
        ModeFilter.CONDITIONAL -> R.string.apps_filter_conditional
        ModeFilter.RESTRICTED -> R.string.apps_filter_restricted
    },
)

@Composable
private fun categoryLabel(category: AppCategory?): String = stringResource(
    when (category) {
        null -> R.string.cat_all
        AppCategory.SOCIAL -> R.string.cat_social
        AppCategory.VIDEO -> R.string.cat_video
        AppCategory.GAME -> R.string.cat_game
        AppCategory.PRODUCTIVITY -> R.string.cat_productivity
        AppCategory.NEWS -> R.string.cat_news
        AppCategory.OTHER -> R.string.cat_other
    },
)

@Composable
private fun modeLabel(row: AppRow): String = stringResource(
    when {
        row.mode == null -> R.string.mode_allowed_unset
        row.mode == AppAccessMode.ALLOWED -> R.string.mode_allowed
        row.mode == AppAccessMode.CONDITIONAL -> R.string.mode_conditional
        else -> R.string.mode_restricted
    },
)

@Composable
private fun modeColor(mode: AppAccessMode): Color = when (mode) {
    AppAccessMode.ALLOWED -> FgColors.Success
    AppAccessMode.CONDITIONAL -> FgColors.Accent
    AppAccessMode.RESTRICTED -> FgColors.Danger
}

@Composable
fun AppsScreen(viewModel: AppsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialogFor by remember { mutableStateOf<AppRow?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.apps_title), onBack = onBack)
        MutedText(stringResource(R.string.apps_note_default))

        if (state.pendingSuggestions.isNotEmpty()) {
            FgCard(title = stringResource(R.string.apps_suggest_title)) {
                MutedText(stringResource(R.string.apps_suggest_body))
                SecondaryButton(
                    text = stringResource(R.string.apps_suggest_apply),
                    onClick = viewModel::applySuggestions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        FgTextField(
            value = state.query,
            onValueChange = viewModel::onQuery,
            label = stringResource(R.string.apps_search),
        )
        ChipRow(
            options = ModeFilter.entries,
            selected = state.modeFilter,
            label = { modeFilterLabel(it) },
            onSelect = viewModel::onModeFilter,
        )
        ChipRow(
            options = listOf<AppCategory?>(null) + AppCategory.entries,
            selected = state.category,
            label = { categoryLabel(it) },
            onSelect = viewModel::onCategory,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (state.selecting) {
                    stringResource(R.string.apps_selected_count, state.selected.size)
                } else {
                    ""
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::toggleSelecting) {
                Text(stringResource(if (state.selecting) R.string.apps_select_done else R.string.apps_select_mode))
            }
        }

        when {
            state.loading -> Spacer(Modifier.weight(1f))
            state.visible.isEmpty() -> MutedText(stringResource(R.string.apps_empty), Modifier.weight(1f))
            else -> LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.visible, key = { it.app.packageName }) { row ->
                    AppRowItem(
                        row = row,
                        selecting = state.selecting,
                        selected = row.app.packageName in state.selected,
                        onClick = {
                            if (state.selecting) viewModel.toggleSelected(row.app.packageName) else dialogFor = row
                        },
                    )
                }
            }
        }

        if (state.selecting && state.selected.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryButton(
                    text = stringResource(R.string.mode_allowed),
                    onClick = { viewModel.setMode(state.selected, AppAccessMode.ALLOWED) },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(R.string.mode_conditional),
                    onClick = { viewModel.setMode(state.selected, AppAccessMode.CONDITIONAL) },
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = stringResource(R.string.mode_restricted),
                    onClick = { viewModel.setMode(state.selected, AppAccessMode.RESTRICTED) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    dialogFor?.let { row ->
        ModeDialog(
            row = row,
            onDismiss = { dialogFor = null },
            onPick = { mode ->
                viewModel.setMode(setOf(row.app.packageName), mode)
                dialogFor = null
            },
        )
    }
}

@Composable
private fun AppRowItem(row: AppRow, selecting: Boolean, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) Checkbox(checked = selected, onCheckedChange = { onClick() })
            AppIcon(packageName = row.app.packageName)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.app.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = row.app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = modeLabel(row),
                style = MaterialTheme.typography.labelMedium,
                color = modeColor(row.effectiveMode),
            )
        }
    }
}

@Composable
private fun ModeDialog(row: AppRow, onDismiss: () -> Unit, onPick: (AppAccessMode) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.app.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MutedText(stringResource(R.string.apps_mode_dialog_title))
                ModeOption(R.string.mode_allowed, R.string.mode_desc_allowed, AppAccessMode.ALLOWED, row.effectiveMode, onPick)
                ModeOption(R.string.mode_conditional, R.string.mode_desc_conditional, AppAccessMode.CONDITIONAL, row.effectiveMode, onPick)
                ModeOption(R.string.mode_restricted, R.string.mode_desc_restricted, AppAccessMode.RESTRICTED, row.effectiveMode, onPick)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ModeOption(
    titleRes: Int,
    descRes: Int,
    mode: AppAccessMode,
    current: AppAccessMode,
    onPick: (AppAccessMode) -> Unit,
) {
    Surface(
        onClick = { onPick(mode) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (mode == current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = modeColor(mode),
            )
            Spacer(Modifier.height(2.dp))
            MutedText(stringResource(descRes))
        }
    }
}
