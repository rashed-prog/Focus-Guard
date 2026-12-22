package com.focusguard.app.feature.rolemodels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.ConfirmDialog
import com.focusguard.app.core.ui.components.FgTextField
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.RoleModelAvatar
import com.focusguard.app.core.ui.components.ScreenHeader
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.core.ui.components.SectionTitle
import com.focusguard.app.domain.model.Quote

private data class QuoteDialogState(val quoteId: Long?, val text: String, val source: String)

@Composable
fun RoleModelDetailScreen(viewModel: RoleModelDetailViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var quoteDialog by remember { mutableStateOf<QuoteDialogState?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImagePicked(uri.toString())
    }

    if (!state.loaded) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader(
            title = stringResource(if (state.id == 0L) R.string.rm_detail_new else R.string.rm_detail_edit),
            onBack = onBack,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            RoleModelAvatar(name = state.form.name, imagePath = state.form.imagePath, size = 72.dp)
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SecondaryButton(
                    text = stringResource(R.string.rm_pick_image),
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
                if (state.form.imagePath != null) {
                    TextButton(onClick = viewModel::onImageRemoved) { Text(stringResource(R.string.rm_remove_image)) }
                }
            }
        }

        FgTextField(value = state.form.name, onValueChange = viewModel::onName, label = stringResource(R.string.rm_field_name))
        FgTextField(value = state.form.field, onValueChange = viewModel::onField, label = stringResource(R.string.rm_field_field))
        FgTextField(
            value = state.form.description,
            onValueChange = viewModel::onDescription,
            label = stringResource(R.string.rm_field_desc),
            singleLine = false,
        )
        PrimaryButton(
            text = stringResource(R.string.rm_save),
            onClick = viewModel::save,
            enabled = state.nameValid,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))
        SectionTitle(stringResource(R.string.rm_quotes_title))
        MutedText(stringResource(R.string.rm_quote_note))

        if (state.id == 0L) {
            MutedText(stringResource(R.string.rm_save_first))
        } else {
            if (state.quotes.isEmpty()) MutedText(stringResource(R.string.rm_quotes_empty))
            state.quotes.forEach { quote ->
                QuoteRow(
                    quote = quote,
                    onFavorite = { viewModel.toggleFavorite(quote) },
                    onEdit = { quoteDialog = QuoteDialogState(quote.id, quote.text, quote.source) },
                    onDelete = { viewModel.deleteQuote(quote.id) },
                )
            }
            SecondaryButton(
                text = stringResource(R.string.rm_quote_add),
                onClick = { quoteDialog = QuoteDialogState(null, "", "") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { confirmDelete = true }) {
                Text(text = stringResource(R.string.rm_delete), color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    quoteDialog?.let { d ->
        QuoteDialog(
            state = d,
            onDismiss = { quoteDialog = null },
            onConfirm = { text, source ->
                val id = d.quoteId
                if (id == null) viewModel.addQuote(text, source) else viewModel.updateQuote(id, text, source)
                quoteDialog = null
            },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.rm_delete),
            body = stringResource(R.string.rm_delete_confirm),
            confirmText = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun QuoteRow(quote: Quote, onFavorite: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                text = quote.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (quote.source.isNotBlank()) {
                MutedText(stringResource(R.string.rm_quote_source_label, quote.source))
            }
            Row {
                TextButton(onClick = onFavorite) {
                    Text(
                        text = stringResource(if (quote.isFavorite) R.string.rm_favorite_on else R.string.rm_favorite_off),
                        color = if (quote.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.action_edit)) }
                TextButton(onClick = onDelete) {
                    Text(text = stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun QuoteDialog(state: QuoteDialogState, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    var text by remember { mutableStateOf(state.text) }
    var source by remember { mutableStateOf(state.source) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (state.quoteId == null) R.string.rm_quote_add else R.string.rm_quote_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FgTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = stringResource(R.string.rm_quote_text),
                    singleLine = false,
                )
                FgTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = stringResource(R.string.rm_quote_source),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text, source) }, enabled = text.trim().length >= 3) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
