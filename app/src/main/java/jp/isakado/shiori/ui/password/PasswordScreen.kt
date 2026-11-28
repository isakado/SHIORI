package jp.isakado.shiori.ui.password

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.isakado.shiori.R
import jp.isakado.shiori.data.model.PasswordEntry
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.UUID

@Composable
fun PasswordScreen(viewModel: PasswordViewModel) {
    val state by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var editorOpen by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<PasswordEntry?>(null) }
    var pendingDeletion by remember { mutableStateOf<PasswordEntry?>(null) }

    val query = state.searchQuery.trim()
    val visibleEntries = remember(state.entries, query) {
        state.entries.filter { entry ->
            query.isEmpty() || listOf(
                entry.title,
                entry.username,
                entry.url,
                entry.note,
            ).any { it.contains(query, ignoreCase = true) }
        }
    }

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
                text = stringResource(R.string.password_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Button(onClick = {
                viewModel.clearError()
                editingEntry = null
                editorOpen = true
            }) {
                Text(stringResource(R.string.password_add))
            }
        }
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_search)) },
            singleLine = true,
        )
        when {
            state.isLoading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            visibleEntries.isEmpty() -> Text(
                text = stringResource(
                    if (query.isEmpty()) R.string.password_empty else R.string.password_no_results,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visibleEntries, key = PasswordEntry::id) { entry ->
                    PasswordCard(
                        entry = entry,
                        onEdit = {
                            viewModel.clearError()
                            editingEntry = entry
                            editorOpen = true
                        },
                        onDelete = { pendingDeletion = entry },
                    )
                }
            }
        }
    }

    if (editorOpen) {
        PasswordEditorDialog(
            entry = editingEntry,
            isSaving = state.isSaving,
            error = state.error,
            onDismiss = {
                editorOpen = false
                viewModel.clearError()
            },
            onSave = { entry ->
                coroutineScope.launch {
                    if (viewModel.save(entry)) {
                        editorOpen = false
                        editingEntry = null
                    }
                }
            },
        )
    }

    val deletion = pendingDeletion
    if (deletion != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletion = null },
            title = { Text(stringResource(R.string.password_delete_title)) },
            text = { Text(stringResource(R.string.password_delete_prompt, deletion.title)) },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        coroutineScope.launch {
                            if (viewModel.delete(deletion.id)) pendingDeletion = null
                        }
                    },
                ) { Text(stringResource(R.string.password_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletion = null }) {
                    Text(stringResource(R.string.password_cancel))
                }
            },
        )
    }
}

@Composable
private fun PasswordCard(
    entry: PasswordEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var passwordVisible by remember(entry.id) { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.username.isNotBlank()) {
                Text(
                    text = stringResource(R.string.password_username_value, entry.username),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = if (passwordVisible) entry.password else "••••••••",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (entry.url.isNotBlank()) {
                Text(
                    text = entry.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(
                    R.string.password_updated_value,
                    DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM,
                        DateFormat.SHORT,
                    ).format(Date(entry.updatedAt)),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { passwordVisible = !passwordVisible }) {
                    Text(
                        stringResource(
                            if (passwordVisible) R.string.password_hide else R.string.password_show,
                        ),
                    )
                }
                TextButton(onClick = {
                    copyPassword(context, entry.password)
                }) { Text(stringResource(R.string.password_copy)) }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.password_edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.password_delete)) }
            }
        }
    }
}

private fun copyPassword(context: Context, password: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("SHIORI password", password))
}

@Composable
private fun PasswordEditorDialog(
    entry: PasswordEntry?,
    isSaving: Boolean,
    error: PasswordUiError?,
    onDismiss: () -> Unit,
    onSave: (PasswordEntry) -> Unit,
) {
    var title by remember(entry?.id) { mutableStateOf(entry?.title.orEmpty()) }
    var username by remember(entry?.id) { mutableStateOf(entry?.username.orEmpty()) }
    var password by remember(entry?.id) { mutableStateOf(entry?.password.orEmpty()) }
    var url by remember(entry?.id) { mutableStateOf(entry?.url.orEmpty()) }
    var note by remember(entry?.id) { mutableStateOf(entry?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (entry == null) R.string.password_add_title else R.string.password_edit_title,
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
                    label = { Text(stringResource(R.string.password_title_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.password_username_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.password_password_field)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.password_url_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.password_note_field)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { PasswordErrorMessage(it) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        PasswordEntry(
                            id = entry?.id ?: UUID.randomUUID().toString(),
                            title = title,
                            username = username,
                            password = password,
                            url = url,
                            note = note,
                            createdAt = entry?.createdAt ?: now,
                            updatedAt = now,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.password_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.password_cancel))
            }
        },
    )
}

@Composable
private fun PasswordErrorMessage(error: PasswordUiError) {
    val message = when (error) {
        PasswordUiError.TITLE_REQUIRED -> R.string.password_error_title_required
        PasswordUiError.PASSWORD_REQUIRED -> R.string.password_error_password_required
        PasswordUiError.ENCRYPTION -> R.string.password_error_encryption
        PasswordUiError.DATABASE -> R.string.password_error_database
        PasswordUiError.INVALID_DATA -> R.string.password_error_invalid_data
    }
    Text(
        text = stringResource(message),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
    )
}
