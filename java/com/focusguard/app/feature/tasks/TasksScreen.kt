package com.focusguard.app.feature.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.ChipRow
import com.focusguard.app.core.ui.components.FgTextField
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.ScreenHeader
import com.focusguard.app.core.util.Digits
import com.focusguard.app.domain.model.Task
import com.focusguard.app.domain.model.TaskPriority

@Composable
private fun priorityLabel(priority: TaskPriority): String = stringResource(
    when (priority) {
        TaskPriority.LOW -> R.string.priority_low
        TaskPriority.MEDIUM -> R.string.priority_medium
        TaskPriority.HIGH -> R.string.priority_high
    },
)

/** null = dialog closed; Task with id 0 = adding. */
@Composable
fun TasksScreen(viewModel: TasksViewModel, onBack: () -> Unit) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Task?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.tasks_title), onBack = onBack)
        Spacer(Modifier.height(8.dp))

        val list = tasks
        if (list != null) {
            val done = list.count { it.isDone }
            MutedText(stringResource(R.string.task_summary, list.size - done, done))
            Spacer(Modifier.height(12.dp))
            if (list.isEmpty()) {
                MutedText(stringResource(R.string.tasks_empty), Modifier.weight(1f))
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            onToggle = { viewModel.setDone(task, it) },
                            onEdit = { editing = task },
                            onDelete = { viewModel.delete(task) },
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = stringResource(R.string.tasks_add),
            onClick = { editing = Task(title = "") },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    editing?.let { task ->
        TaskDialog(
            initial = task,
            onDismiss = { editing = null },
            onSave = {
                viewModel.save(it)
                editing = null
            },
        )
    }
}

@Composable
private fun TaskRow(task: Task, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(modifier = Modifier.padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.isDone, onCheckedChange = onToggle)
            Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                    color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                val meta = buildList {
                    add(priorityLabel(task.priority))
                    task.estimatedMinutes?.let { add(stringResource(R.string.task_minutes, it)) }
                }.joinToString(" · ")
                MutedText(meta)
                if (task.description.isNotBlank()) MutedText(task.description)
            }
            TextButton(onClick = onEdit) { Text(stringResource(R.string.action_edit)) }
            TextButton(onClick = onDelete) {
                Text(text = stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun TaskDialog(initial: Task, onDismiss: () -> Unit, onSave: (Task) -> Unit) {
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var priority by remember { mutableStateOf(initial.priority) }
    var minutesText by remember { mutableStateOf(initial.estimatedMinutes?.toString().orEmpty()) }

    val minutes = Digits.parsePositiveInt(minutesText, max = 1440)
    val minutesInvalid = minutesText.isNotBlank() && minutes == null
    val canSave = title.trim().isNotEmpty() && !minutesInvalid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial.id == 0L) R.string.task_dialog_add else R.string.task_dialog_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FgTextField(value = title, onValueChange = { title = it }, label = stringResource(R.string.task_field_title))
                FgTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = stringResource(R.string.task_field_desc),
                    singleLine = false,
                )
                FgTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it },
                    label = stringResource(R.string.task_field_minutes),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (minutesInvalid) stringResource(R.string.task_error_minutes) else null,
                )
                MutedText(stringResource(R.string.task_priority))
                ChipRow(
                    options = TaskPriority.entries,
                    selected = priority,
                    label = { priorityLabel(it) },
                    onSelect = { priority = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            description = description.trim(),
                            priority = priority,
                            estimatedMinutes = minutes,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
