package com.focusguard.app.feature.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.FgTextField
import com.focusguard.app.core.ui.components.ItemRow
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.core.ui.titleRes
import com.focusguard.app.domain.model.ProfileItemKind

private data class ItemDialogState(
    val kind: ProfileItemKind,
    val itemId: Long?,
    val initialText: String,
)

@Composable
fun GoalsScreen(viewModel: GoalsViewModel, onBack: () -> Unit) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<ItemDialogState?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.onb_back)) }
        Text(
            text = stringResource(R.string.goals_screen_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        ProfileItemKind.entries.forEach { kind ->
            val ofKind = items.filter { it.kind == kind }
            Text(
                text = stringResource(kind.titleRes()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (ofKind.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_section),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ofKind.forEach { item ->
                ItemRow(
                    text = item.text,
                    onRemove = { viewModel.delete(item.id) },
                    onEdit = { dialog = ItemDialogState(kind, item.id, item.text) },
                )
            }
            SecondaryButton(
                text = stringResource(R.string.action_add),
                onClick = { dialog = ItemDialogState(kind, null, "") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    dialog?.let { d ->
        ItemDialog(
            state = d,
            onDismiss = { dialog = null },
            onConfirm = { text ->
                val id = d.itemId
                if (id == null) viewModel.add(d.kind, text) else viewModel.update(id, text)
                dialog = null
            },
        )
    }
}

@Composable
private fun ItemDialog(state: ItemDialogState, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(state.initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (state.itemId == null) R.string.dialog_add_title else R.string.dialog_edit_title,
                ),
            )
        },
        text = {
            FgTextField(
                value = text,
                onValueChange = { text = it },
                label = stringResource(state.kind.titleRes()),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
