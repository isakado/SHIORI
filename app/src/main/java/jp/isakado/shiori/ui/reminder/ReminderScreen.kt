package jp.isakado.shiori.ui.reminder

import android.Manifest
import android.app.DatePickerDialog
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import jp.isakado.shiori.R
import jp.isakado.shiori.data.model.Reminder
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Date
import java.util.UUID

@Composable
fun ReminderScreen(viewModel: ReminderViewModel) {
    val state by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationAccessEnabled by remember {
        mutableStateOf(hasNotificationAccess(context))
    }
    var notificationPermissionDenied by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationPermissionDenied = !granted
        notificationAccessEnabled = hasNotificationAccess(context)
    }
    var editorOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var pendingDeletion by remember { mutableStateOf<Reminder?>(null) }
    var selectedReminderId by remember { mutableStateOf<String?>(null) }
    var calendarView by remember { mutableStateOf(false) }
    var displayedMonth by remember { mutableStateOf(startOfMonth()) }
    var selectedDate by remember { mutableStateOf(startOfToday()) }
    var newReminderDueAt by remember { mutableStateOf(startOfToday()) }
    val selectedReminder = state.reminders.firstOrNull { it.id == selectedReminderId }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationAccessEnabled = hasNotificationAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
                    newReminderDueAt = if (calendarView) selectedDate else startOfToday()
                    editorOpen = true
                }) {
                    Text(stringResource(R.string.reminder_add))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                FilterChip(
                    selected = !calendarView,
                    onClick = { calendarView = false },
                    label = { Text(stringResource(R.string.reminder_list_view)) },
                )
                Spacer(modifier = Modifier.size(8.dp))
                FilterChip(
                    selected = calendarView,
                    onClick = { calendarView = true },
                    label = { Text(stringResource(R.string.reminder_calendar_view)) },
                )
            }
            if (!notificationAccessEnabled) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.reminder_notification_permission_message),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(
                            onClick = {
                                if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                    PackageManager.PERMISSION_GRANTED &&
                                    !notificationPermissionDenied
                                ) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                } else {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                    )
                                }
                            },
                        ) {
                            Text(stringResource(R.string.reminder_notification_permission_action))
                        }
                    }
                }
            }
            if (calendarView) {
                ReminderCalendar(
                    reminders = state.reminders,
                    isLoading = state.isLoading,
                    displayedMonth = displayedMonth,
                    selectedDate = selectedDate,
                    modifier = Modifier.weight(1f),
                    onSelectDate = { selectedDate = it },
                    onChangeMonth = { offset ->
                        val updatedMonth = shiftMonth(displayedMonth, offset)
                        displayedMonth = updatedMonth
                        selectedDate = updatedMonth
                    },
                    onToday = {
                        displayedMonth = startOfMonth()
                        selectedDate = startOfToday()
                    },
                    onOpenReminder = { selectedReminderId = it.id },
                    onToggleCompleted = { reminder ->
                        coroutineScope.launch {
                            viewModel.save(reminder.copy(isCompleted = !reminder.isCompleted))
                        }
                    },
                )
            } else {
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
            initialDueAt = newReminderDueAt,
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
private fun ReminderCalendar(
    reminders: List<Reminder>,
    isLoading: Boolean,
    displayedMonth: Long,
    selectedDate: Long,
    modifier: Modifier = Modifier,
    onSelectDate: (Long) -> Unit,
    onChangeMonth: (Int) -> Unit,
    onToday: () -> Unit,
    onOpenReminder: (Reminder) -> Unit,
    onToggleCompleted: (Reminder) -> Unit,
) {
    val calendar = Calendar.getInstance().apply { timeInMillis = displayedMonth }
    val dayCells = remember(displayedMonth) { monthDayCells(displayedMonth) }
    val remindersByDate = remember(reminders) {
        reminders.groupBy { startOfDay(it.dueAt) }
    }
    val selectedReminders = remember(reminders, selectedDate) {
        reminders
            .filter { startOfDay(it.dueAt) == selectedDate }
            .sortedWith(compareBy<Reminder> { it.isCompleted }.thenBy { it.title })
    }
    val weekdays = remember {
        val firstDayOfWeek = Calendar.getInstance().firstDayOfWeek
        val shortWeekdays = DateFormatSymbols.getInstance().shortWeekdays
        List(7) { index ->
            shortWeekdays[(firstDayOfWeek - 1 + index) % 7 + 1]
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = { onChangeMonth(-1) }) {
                Text(stringResource(R.string.reminder_calendar_previous_month))
            }
            Text(
                text = stringResource(
                    R.string.reminder_calendar_month,
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH) + 1,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onToday) {
                    Text(stringResource(R.string.reminder_calendar_today))
                }
                TextButton(onClick = { onChangeMonth(1) }) {
                    Text(stringResource(R.string.reminder_calendar_next_month))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEach { weekday ->
                Text(
                    text = weekday,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        dayCells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(modifier = Modifier.weight(1f).height(40.dp))
                    } else {
                        val dayTimestamp = startOfDay(
                            Calendar.getInstance().apply {
                                timeInMillis = displayedMonth
                                set(Calendar.DAY_OF_MONTH, day)
                            }.timeInMillis,
                        )
                        val dayReminders = remindersByDate[dayTimestamp].orEmpty()
                        val isSelected = dayTimestamp == selectedDate
                        val isToday = dayTimestamp == startOfToday()
                        val backgroundColor = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            isToday -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        }
                        Card(
                            onClick = { onSelectDate(dayTimestamp) },
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = backgroundColor,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = day.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(
                                    modifier = Modifier.height(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (dayReminders.any { !it.isCompleted }) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.primary,
                                                    CircleShape,
                                                ),
                                        )
                                    }
                                    if (dayReminders.any(Reminder::isCompleted)) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.secondary,
                                                    CircleShape,
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Text(
                    stringResource(R.string.reminder_calendar_pending),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(MaterialTheme.colorScheme.secondary, CircleShape),
                )
                Text(
                    stringResource(R.string.reminder_calendar_completed),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Text(
            text = stringResource(
                R.string.reminder_calendar_selected_date,
                formatDate(selectedDate),
            ),
            style = MaterialTheme.typography.titleSmall,
        )
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            selectedReminders.isEmpty() -> Text(
                text = stringResource(R.string.reminder_calendar_no_reminders),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(selectedReminders, key = Reminder::id) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        onOpen = { onOpenReminder(reminder) },
                        onToggleCompleted = { onToggleCompleted(reminder) },
                    )
                }
            }
        }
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
    initialDueAt: Long,
    isSaving: Boolean,
    error: ReminderUiError?,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
) {
    val context = LocalContext.current
    var title by remember(reminder?.id) { mutableStateOf(reminder?.title.orEmpty()) }
    var dueAt by remember(reminder?.id) {
        mutableStateOf(reminder?.dueAt ?: initialDueAt)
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

private fun hasNotificationAccess(context: Context): Boolean {
    val hasRuntimePermission =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    return hasRuntimePermission &&
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
}

private fun startOfMonth(): Long =
    Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun shiftMonth(month: Long, offset: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = month
        add(Calendar.MONTH, offset)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

internal fun monthDayCells(
    month: Long,
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek,
): List<Int?> {
    val calendar = Calendar.getInstance().apply { timeInMillis = month }
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val leadingDays = (calendar.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
    val cellCount = ((leadingDays + daysInMonth + 6) / 7) * 7
    return List(cellCount) { index ->
        (index - leadingDays + 1).takeIf { it in 1..daysInMonth }
    }
}

private fun startOfDay(milliseconds: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = milliseconds
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun formatDate(milliseconds: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(milliseconds))
