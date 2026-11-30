package jp.isakado.shiori

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import jp.isakado.shiori.data.local.AppDatabase
import jp.isakado.shiori.data.model.Memo
import jp.isakado.shiori.data.model.Recipe
import jp.isakado.shiori.data.model.Reminder
import jp.isakado.shiori.data.repository.MemoRepository
import jp.isakado.shiori.data.repository.PasswordRepository
import jp.isakado.shiori.data.repository.RecipeRepository
import jp.isakado.shiori.data.repository.ReminderRepository
import jp.isakado.shiori.data.security.MemoCipher
import jp.isakado.shiori.data.security.PasswordCipher
import jp.isakado.shiori.data.security.RecipeCipher
import jp.isakado.shiori.notification.ReminderNotificationScheduler
import jp.isakado.shiori.ui.memo.MemoScreen
import jp.isakado.shiori.ui.memo.MemoViewModel
import jp.isakado.shiori.ui.memo.MemoViewModelFactory
import jp.isakado.shiori.ui.password.PasswordScreen
import jp.isakado.shiori.ui.password.PasswordViewModel
import jp.isakado.shiori.ui.password.PasswordViewModelFactory
import jp.isakado.shiori.ui.recipe.RecipeScreen
import jp.isakado.shiori.ui.recipe.RecipeViewModel
import jp.isakado.shiori.ui.recipe.RecipeViewModelFactory
import jp.isakado.shiori.ui.reminder.ReminderScreen
import jp.isakado.shiori.ui.reminder.ReminderViewModel
import jp.isakado.shiori.ui.reminder.ReminderViewModelFactory
import jp.isakado.shiori.ui.theme.ShioriTheme
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class MainTab(val label: String) {
    Home("ホーム"),
    Memos("メモ"),
    Passwords("パスワード"),
    Reminders("期限"),
    Settings("設定"),
    Recipes("レシピ"),
}

class MainActivity : ComponentActivity() {
    private lateinit var memoExportLauncher: ActivityResultLauncher<String>
    private var pendingMemoExportJson: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        memoExportLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            val json = pendingMemoExportJson
            pendingMemoExportJson = null
            if (uri == null) return@registerForActivityResult
            if (json == null) {
                Toast.makeText(
                    this,
                    R.string.home_export_error,
                    Toast.LENGTH_SHORT,
                ).show()
                return@registerForActivityResult
            }

            try {
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8).use { writer ->
                    if (writer == null) throw IOException("Could not open export destination.")
                    writer.write(json)
                }
                Toast.makeText(
                    this,
                    R.string.home_export_success,
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (_: IOException) {
                Toast.makeText(
                    this,
                    R.string.home_export_error,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_SECURE,
            android.view.WindowManager.LayoutParams.FLAG_SECURE,
        )
        setContent {
            ShioriTheme {
                val database = remember { AppDatabase.getInstance(applicationContext) }
                val repository = remember(database) {
                    MemoRepository(database.memoDao(), MemoCipher())
                }
                val memoViewModel: MemoViewModel = viewModel(
                    factory = remember(repository) { MemoViewModelFactory(repository) },
                )
                val passwordRepository = remember(database) {
                    PasswordRepository(database.passwordDao(), PasswordCipher())
                }
                val passwordViewModel: PasswordViewModel = viewModel(
                    factory = remember(passwordRepository) {
                        PasswordViewModelFactory(passwordRepository)
                    },
                )
                val reminderRepository = remember(database) {
                    ReminderRepository(database.reminderDao())
                }
                val reminderViewModel: ReminderViewModel = viewModel(
                    factory = remember(reminderRepository) {
                        ReminderViewModelFactory(reminderRepository)
                    },
                )
                val recipeRepository = remember(database) {
                    RecipeRepository(database.recipeDao(), RecipeCipher())
                }
                val recipeViewModel: RecipeViewModel = viewModel(
                    factory = remember(recipeRepository) {
                        RecipeViewModelFactory(recipeRepository)
                    },
                )
                val memoState by memoViewModel.uiState.collectAsState()
                val reminderState by reminderViewModel.uiState.collectAsState()
                val recipeState by recipeViewModel.uiState.collectAsState()
                val reminderNotificationScheduler = remember {
                    ReminderNotificationScheduler(applicationContext)
                }
                LaunchedEffect(
                    reminderState.isLoading,
                    reminderState.error,
                    reminderState.reminders,
                ) {
                    if (!reminderState.isLoading && reminderState.error == null) {
                        reminderNotificationScheduler.sync(reminderState.reminders)
                    }
                }
                var categories by remember {
                    mutableStateOf(loadMemoCategories(applicationContext))
                }
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            MainTab.entries.forEachIndexed { index, tab ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = {},
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    },
                ) { contentPadding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                recentMemos = memoState.memos.take(3),
                                totalMemoCount = memoState.memos.size,
                                recentRecipes = recipeState.recipes.take(3),
                                totalRecipeCount = recipeState.recipes.size,
                                upcomingReminders = selectHomeReminders(reminderState.reminders),
                                isLoadingReminders = reminderState.isLoading,
                                onOpenMemos = { selectedTab = 1 },
                                onOpenRecipes = { selectedTab = 5 },
                                onOpenReminders = { selectedTab = 3 },
                                onExport = {
                                    pendingMemoExportJson = buildMemoExportJson(memoState.memos)
                                    val timestamp = SimpleDateFormat(
                                        "yyyy-MM-dd_HHmmss",
                                        Locale.getDefault(),
                                    ).format(Date())
                                    memoExportLauncher.launch("shiori-memos-$timestamp.json")
                                },
                            )
                            1 -> MemoScreen(memoViewModel, categories)
                            2 -> PasswordScreen(passwordViewModel)
                            3 -> ReminderScreen(reminderViewModel)
                            4 -> SettingsScreen(
                                categories = categories,
                                onCategoriesChanged = { updatedCategories ->
                                    categories = updatedCategories
                                    getSharedPreferences(
                                        CATEGORY_PREFERENCES,
                                        MODE_PRIVATE,
                                    ).edit()
                                        .putStringSet(
                                            CATEGORY_LIST_KEY,
                                            updatedCategories.toSet(),
                                        )
                                        .apply()
                                },
                            )
                            5 -> RecipeScreen(recipeViewModel)
                            else -> PlaceholderScreen(MainTab.entries[selectedTab])
                        }
                    }
                }
            }
        }
    }
}

private const val CATEGORY_PREFERENCES = "shiori_settings"
private const val CATEGORY_LIST_KEY = "memo_categories"

private fun loadMemoCategories(context: Context): List<String> {
    val categories = context.getSharedPreferences(CATEGORY_PREFERENCES, Context.MODE_PRIVATE)
        .getStringSet(CATEGORY_LIST_KEY, null)
        .orEmpty()
        .filter(String::isNotBlank)
        .distinct()
        .sorted()
    return categories.ifEmpty { listOf("その他") }
}

private fun selectHomeReminders(reminders: List<Reminder>): List<Reminder> {
    val today = startOfToday()
    val endOfWindow = Calendar.getInstance().apply {
        timeInMillis = today
        add(Calendar.DAY_OF_YEAR, 7)
    }.timeInMillis
    val pendingReminders = reminders.filterNot(Reminder::isCompleted)
    val overdue = pendingReminders
        .filter { it.dueAt < today }
        .sortedByDescending(Reminder::dueAt)
    val upcoming = pendingReminders
        .filter { it.dueAt >= today && it.dueAt < endOfWindow }
        .sortedBy(Reminder::dueAt)

    return if (upcoming.isEmpty()) {
        overdue.take(3)
    } else {
        overdue.take(1) + upcoming.take(2)
    }
}

private fun startOfToday(): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun homeReminderDateLabel(context: Context, reminder: Reminder): String {
    val today = startOfToday()
    val dueAtStartOfDay = Calendar.getInstance().apply {
        timeInMillis = reminder.dueAt
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return when {
        dueAtStartOfDay < today -> context.getString(R.string.home_reminder_overdue)
        dueAtStartOfDay == today -> context.getString(R.string.home_reminder_today)
        else -> context.getString(
            R.string.home_reminder_due_date,
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(reminder.dueAt)),
        )
    }
}

@androidx.compose.runtime.Composable
private fun HomeScreen(
    recentMemos: List<Memo>,
    totalMemoCount: Int,
    recentRecipes: List<Recipe>,
    totalRecipeCount: Int,
    upcomingReminders: List<Reminder>,
    isLoadingReminders: Boolean,
    onOpenMemos: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenReminders: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_memo_count, totalMemoCount),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.home_saved_count_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_security_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.home_security_description),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Card(
            onClick = onOpenRecipes,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.home_recipe_menu),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    stringResource(R.string.home_recipe_count, totalRecipeCount),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    stringResource(R.string.home_recipe_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                if (recentRecipes.isNotEmpty()) {
                    Text(
                        recentRecipes.joinToString(" ・ ") { it.title },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                }
                Text(
                    stringResource(R.string.home_open_recipes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_upcoming_reminders),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
            )
            TextButton(onClick = onOpenReminders) {
                Text(stringResource(R.string.home_open_reminders))
            }
        }
        when {
            isLoadingReminders -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            upcomingReminders.isEmpty() -> Text(
                text = stringResource(R.string.home_no_upcoming_reminders),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                upcomingReminders.forEach { reminder ->
                    Card(
                        onClick = onOpenReminders,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = reminder.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                            )
                            Text(
                                text = homeReminderDateLabel(context, reminder),
                                modifier = Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (reminder.dueAt < startOfToday()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.home_recent_memos),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
        )
        if (recentMemos.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Text(
                    text = stringResource(R.string.home_no_memos),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recentMemos.forEach { memo ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = memo.title,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (memo.isFavorite) {
                                    Text(
                                        text = stringResource(R.string.memo_favorite_mark),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                            if (memo.content.isNotBlank()) {
                                Text(
                                    text = memo.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        Button(
            onClick = onOpenMemos,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.home_open_memos))
        }
        Button(
            onClick = onExport,
            enabled = recentMemos.isNotEmpty() || totalMemoCount > 0,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.home_export_memos))
        }
    }
}

private fun buildMemoExportJson(memos: List<Memo>): String {
    val memoArray = JSONArray()
    memos.forEach { memo ->
        memoArray.put(
            JSONObject()
                .put("id", memo.id)
                .put("title", memo.title)
                .put("content", memo.content)
                .put("category", memo.category)
                .put("isFavorite", memo.isFavorite)
                .put("createdAt", memo.createdAt)
                .put("updatedAt", memo.updatedAt),
        )
    }
    return JSONObject()
        .put("app", "SHIORI")
        .put("exportedAt", System.currentTimeMillis())
        .put("memos", memoArray)
        .toString(2)
}

@androidx.compose.runtime.Composable
private fun SettingsScreen(
    categories: List<String>,
    onCategoriesChanged: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    var newCategory by remember { mutableStateOf("") }
    var categoryError by remember { mutableIntStateOf(0) }
    val versionName = try {
        context.packageManager
            .getPackageInfo(context.packageName, 0)
            .versionName
            ?: "-"
    } catch (_: Exception) {
        "-"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_version),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = versionName,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_categories),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newCategory,
                onValueChange = {
                    newCategory = it
                    categoryError = 0
                },
                label = { Text(stringResource(R.string.settings_category_new)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val normalized = newCategory.trim()
                    categoryError = when {
                        normalized.isEmpty() -> R.string.settings_category_error_empty
                        categories.any { it.equals(normalized, ignoreCase = true) } ->
                            R.string.settings_category_error_duplicate
                        else -> 0
                    }
                    if (categoryError == 0) {
                        onCategoriesChanged((categories + normalized).sorted())
                        newCategory = ""
                    }
                },
            ) {
                Text(stringResource(R.string.settings_category_add))
            }
        }
        if (categoryError != 0) {
            Text(
                text = stringResource(categoryError),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories) { category ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(category, modifier = Modifier.weight(1f))
                        TextButton(
                            enabled = categories.size > 1,
                            onClick = {
                                onCategoriesChanged(categories - category)
                            },
                        ) {
                            Text(stringResource(R.string.settings_category_delete))
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun PlaceholderScreen(tab: MainTab) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(tab.label, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(R.string.feature_not_implemented),
            modifier = Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
