package jp.isakado.shiori.ui.memo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.isakado.shiori.R
import jp.isakado.shiori.data.model.Memo
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.UUID

@Composable
fun MemoScreen(viewModel: MemoViewModel, categories: List<String>) {
    val state by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var editorOpen by remember { mutableStateOf(false) }
    var editingMemo by remember { mutableStateOf<Memo?>(null) }
    var memoPendingDeletion by remember { mutableStateOf<Memo?>(null) }
    var selectedMemoId by remember { mutableStateOf<String?>(null) }
    val selectedMemo = state.memos.firstOrNull { it.id == selectedMemoId }
    BackHandler(enabled = selectedMemo != null) {
        selectedMemoId = null
    }

    val query = state.searchQuery.trim()
    val visibleMemos = remember(state.memos, query) {
        state.memos
            .filter { memo ->
                query.isEmpty() || listOf(
                    memo.title,
                    memo.content,
                    memo.category,
                ).any { it.contains(query, ignoreCase = true) }
            }
            .sortedWith(
                compareByDescending<Memo> { it.isFavorite }
                    .thenByDescending { it.updatedAt },
            )
    }

    if (selectedMemo == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.memo_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Button(
                    onClick = {
                        viewModel.clearError()
                        editingMemo = null
                        editorOpen = true
                    },
                ) {
                    Text(stringResource(R.string.memo_add))
                }
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.memo_search)) },
                singleLine = true,
            )

            if (!editorOpen && memoPendingDeletion == null) {
                state.error?.let { error ->
                    MemoErrorMessage(
                        error = error,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = viewModel::retryLoading) {
                        Text(stringResource(R.string.memo_retry))
                    }
                }
            }

            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                state.error != null && state.memos.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.memo_unavailable),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.memos.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.memo_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                visibleMemos.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.memo_no_results),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(visibleMemos, key = Memo::id) { memo ->
                            MemoCard(
                                memo = memo,
                                onClick = { selectedMemoId = memo.id },
                                onFavoriteToggle = {
                                    coroutineScope.launch {
                                        viewModel.setFavorite(memo, !memo.isFavorite)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    } else {
        MemoDetailScreen(
            memo = selectedMemo,
            onBack = { selectedMemoId = null },
            onEdit = {
                viewModel.clearError()
                editingMemo = selectedMemo
                editorOpen = true
            },
            onDelete = { memoPendingDeletion = selectedMemo },
            onFavoriteToggle = {
                coroutineScope.launch {
                    viewModel.setFavorite(selectedMemo, !selectedMemo.isFavorite)
                }
            },
        )
    }

    if (editorOpen) {
        MemoEditorDialog(
            memo = editingMemo,
            categories = categories,
            isSaving = state.isSaving,
            error = state.error,
            onDismiss = {
                editorOpen = false
                viewModel.clearError()
            },
            onSave = { memo ->
                coroutineScope.launch {
                    if (viewModel.save(memo)) {
                        editorOpen = false
                        editingMemo = null
                    }
                }
            },
        )
    }

    val pendingDeletion = memoPendingDeletion
    if (pendingDeletion != null) {
        AlertDialog(
            onDismissRequest = { memoPendingDeletion = null },
            title = { Text(stringResource(R.string.memo_delete_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.memo_delete_prompt, pendingDeletion.title))
                    state.error?.let { error ->
                        Spacer(modifier = Modifier.height(8.dp))
                        MemoErrorMessage(error = error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        coroutineScope.launch {
                            if (viewModel.delete(pendingDeletion.id)) {
                                memoPendingDeletion = null
                                selectedMemoId = null
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.memo_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { memoPendingDeletion = null }) {
                    Text(stringResource(R.string.memo_cancel))
                }
            },
        )
    }
}

@Composable
private fun MemoCard(
    memo: Memo,
    onClick: () -> Unit,
    onFavoriteToggle: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = memo.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onFavoriteToggle) {
                    Text(
                        text = if (memo.isFavorite) {
                            stringResource(R.string.memo_favorite_mark)
                        } else {
                            "☆"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (memo.content.isNotBlank()) {
                Text(
                    text = memo.content,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.memo_category_value, memo.category),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MemoDetailScreen(
    memo: Memo,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFavoriteToggle: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.memo_back_to_list))
        }
        Text(
            text = memo.title,
            style = MaterialTheme.typography.headlineMedium,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.memo_category_value, memo.category),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = memo.content.ifBlank { stringResource(R.string.memo_no_content) },
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(
                        R.string.memo_updated_value,
                        DateFormat.getDateTimeInstance(
                            DateFormat.MEDIUM,
                            DateFormat.SHORT,
                        ).format(Date(memo.updatedAt)),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onFavoriteToggle) {
                Text(
                    text = if (memo.isFavorite) {
                        "${stringResource(R.string.memo_favorite_mark)} ${stringResource(R.string.memo_favorite)}"
                    } else {
                        "☆ ${stringResource(R.string.memo_favorite)}"
                    },
                )
            }
            Button(onClick = onEdit) {
                Text(stringResource(R.string.memo_edit))
            }
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.memo_delete))
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MemoEditorDialog(
    memo: Memo?,
    categories: List<String>,
    isSaving: Boolean,
    error: MemoUiError?,
    onDismiss: () -> Unit,
    onSave: (Memo) -> Unit,
) {
    var title by remember(memo?.id) { mutableStateOf(memo?.title.orEmpty()) }
    var content by remember(memo?.id) { mutableStateOf(memo?.content.orEmpty()) }
    var category by remember(memo?.id) {
        mutableStateOf(memo?.category ?: categories.firstOrNull() ?: "その他")
    }
    var categoryMenuExpanded by remember(memo?.id) { mutableStateOf(false) }
    var favorite by remember(memo?.id) { mutableStateOf(memo?.isFavorite ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (memo == null) R.string.memo_add_title else R.string.memo_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.memo_title_field)) },
                    singleLine = true,
                    isError = error == MemoUiError.TITLE_REQUIRED,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.memo_content_field)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = categoryMenuExpanded,
                    onExpandedChange = { categoryMenuExpanded = it },
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.memo_category_field)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(
                                expanded = categoryMenuExpanded,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false },
                    ) {
                        (categories + category).distinct().forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    category = option
                                    categoryMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = favorite,
                        onCheckedChange = { favorite = it },
                    )
                    Text(stringResource(R.string.memo_favorite))
                }
                error?.let { MemoErrorMessage(error = it) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        Memo(
                            id = memo?.id ?: UUID.randomUUID().toString(),
                            title = title,
                            content = content,
                            category = category,
                            tags = emptyList(),
                            isFavorite = favorite,
                            createdAt = memo?.createdAt ?: now,
                            updatedAt = now,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.memo_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.memo_cancel))
            }
        },
    )
}

@Composable
private fun MemoErrorMessage(
    error: MemoUiError,
    modifier: Modifier = Modifier,
) {
    val message = when (error) {
        MemoUiError.TITLE_REQUIRED -> R.string.memo_error_title_required
        MemoUiError.ENCRYPTION -> R.string.memo_error_encryption
        MemoUiError.DATABASE -> R.string.memo_error_database
        MemoUiError.INVALID_DATA -> R.string.memo_error_invalid_data
    }
    Text(
        text = stringResource(message),
        modifier = modifier,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
    )
}
