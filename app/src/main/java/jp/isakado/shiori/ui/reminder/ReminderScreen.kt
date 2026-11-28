package jp.isakado.shiori.ui.reminder

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.isakado.shiori.R
import jp.isakado.shiori.data.model.Reminder
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.UUID

@Composable
fun ReminderScreen(viewModel: ReminderViewModel) {
    val state by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var editorOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var pendingDeletion by remember { mutableStateOf<Reminder?>(null) }
    var selectedReminderId by remember { mutableStateOf<String?>(null) }
    val selectedReminder = state.reminders.firstOrNull { it.id == selectedReminderId }

    BackHandler(enabled = selectedReminder != null) {
        selectedReminderId = null
    }

    val query = state.searchQuery.trim()
    val visibleReminders = remember(state.reminders, query) {
        state.reminders.filter { reminder ->
            query.isEmpty() ||
                reminder.title.contains(query, ignoreCase = true) ||
                reminder.note.contains(query, ignoreCase = true)
        }
    }

    if (selectedReminder == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.reminder_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Button(onClick = {
                    viewModel.clearError()
                    editingReminder = null
                    editorOpen = true
                }) {
                    Text(stringResource(R.string.reminder_add))
                }
            }
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.reminder_search)) },
                singleLine = true,
            )
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                visibleReminders.isEmpty() -> Text(
                    text = stringResource(
                        if (query.isEmpty()) R.string.reminder_empty else R.string.reminder_no_results,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visibleReminders, key = Reminder::id) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            onOpen = { selectedReminderId = reminder.id },
                            onToggleCompleted = {
                                coroutineScope.launch {
                                    viewModel.save(reminder.copy(isCompleted = !reminder.isCompleted))
                                }
                            },
                        )
                    }
                }
            }
        }
    } else {
        ReminderDetail(
            reminder = selectedReminder,
            onBack = { selectedReminderId = null },
            onEdit = {
                viewModel.clearError()
                editingReminder = selectedReminder
                editorOpen = true
            },
            onDelete = { pendingDeletion = selectedReminder },
        )
    }

    if (editorOpen) {
        ReminderEditorDialog(
            reminder = editingReminder,
            isSaving = state.isSaving,
            error = state.error,
            onDismiss = {
                editorOpen = false
                viewModel.clearError()
            },
            onSave = { reminder ->
                coroutineScope.launch {
                    if (viewModel.save(reminder)) {
                        editorOpen = false
                        editingReminder = null
                        if (selectedReminder != null) selectedReminderId = null
                    }
                }
            },
        )
    }

    val deletion = pendingDeletion
    if (deletion != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletion = null },
            title = { Text(stringResource(R.string.reminder_delete_title)) },
            text = { Text(stringResource(R.string.reminder_delete_prompt, deletion.title)) },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        coroutineScope.launch {
                            if (viewModel.delete(deletion.id)) {
                                pendingDeletion = null
                                selectedReminderId = null
                            }
                        }
                    },
                ) { Text(stringResource(R.string.reminder_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletion = null }) {
                    Text(stringResource(R.string.reminder_cancel))
                }
            },
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    onOpen: () -> Unit,
    onToggleCompleted: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = reminder.isCompleted,
                onCheckedChange = { onToggleCompleted() },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (reminder.isCompleted) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatDate(reminder.dueAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (reminder.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else if (reminder.dueAt < startOfToday()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun ReminderDetail(
    reminder: Reminder,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.reminder_back))
        }
        Text(
            text = reminder.title,
            style = MaterialTheme.typography.headlineMedium,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.reminder_due_value, formatDate(reminder.dueAt)),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(
                        R.string.reminder_status_value,
                        if (reminder.isCompleted) {
                            stringResource(R.string.reminder_completed)
                        } else {
                            stringResource(R.string.reminder_pending)
                        },
                    ),
                )
                if (reminder.note.isNotBlank()) {
                    Text(reminder.note, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.reminder_edit))
            }
            TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.reminder_delete))
            }
        }
    }
}

@Composable
private fun ReminderEditorDialog(
    reminder: Reminder?,
    isSaving: Boolean,
    error: ReminderUiError?,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
) {
    val context = LocalContext.current
    var title by remember(reminder?.id) { mutableStateOf(reminder?.title.orEmpty()) }
    var dueAt by remember(reminder?.id) {
        mutableStateOf(reminder?.dueAt ?: startOfToday())
    }
    var note by remember(reminder?.id) { mutableStateOf(reminder?.note.orEmpty()) }
    var completed by remember(reminder?.id) {
        mutableStateOf(reminder?.isCompleted ?: false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (reminder == null) R.string.reminder_add_title else R.string.reminder_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.reminder_name_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = {
                        val initial = Calendar.getInstance().apply { timeInMillis = dueAt }
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                dueAt = Calendar.getInstance().apply {
                                    set(year, month, dayOfMonth, 0, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis
                            },
                            initial.get(Calendar.YEAR),
                            initial.get(Calendar.MONTH),
                            initial.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(formatDate(dueAt))
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.reminder_note_field)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = completed,
                        onCheckedChange = { completed = it },
                    )
                    Text(stringResource(R.string.reminder_completed))
                }
                if (error == ReminderUiError.TITLE_REQUIRED) {
                    Text(
                        text = stringResource(R.string.reminder_error_title_required),
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (error == ReminderUiError.DATABASE) {
                    Text(
                        text = stringResource(R.string.reminder_error_database),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        Reminder(
                            id = reminder?.id ?: UUID.randomUUID().toString(),
                            title = title,
                            dueAt = dueAt,
                            note = note,
                            isCompleted = completed,
                            createdAt = reminder?.createdAt ?: now,
                            updatedAt = now,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.reminder_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.reminder_cancel))
            }
        },
    )
}

private fun startOfToday(): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun formatDate(milliseconds: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(milliseconds))
