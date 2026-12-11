package jp.isakado.shiori.ui.recipe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.isakado.shiori.R
import jp.isakado.shiori.data.model.Recipe
import jp.isakado.shiori.data.model.RecipeIngredient
import java.util.UUID
import kotlinx.coroutines.launch

private val RECIPE_CATEGORIES = listOf("和食", "洋食", "中華", "お菓子", "その他")

@Composable
fun RecipeScreen(viewModel: RecipeViewModel) {
    val state by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("") }
    var selectedRecipeId by remember { mutableStateOf<String?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var editingRecipe by remember { mutableStateOf<Recipe?>(null) }
    var recipePendingDeletion by remember { mutableStateOf<Recipe?>(null) }
    val selectedRecipe = state.recipes.firstOrNull { it.id == selectedRecipeId }
    BackHandler(enabled = selectedRecipe != null) {
        selectedRecipeId = null
    }

    val categories = remember(state.recipes) {
        (RECIPE_CATEGORIES + state.recipes.map(Recipe::category)).distinct()
    }
    val visibleRecipes = remember(state.recipes, searchQuery, categoryFilter) {
        state.recipes.filter { recipe ->
            (categoryFilter.isEmpty() || recipe.category == categoryFilter) &&
                (searchQuery.isBlank() || listOf(
                    recipe.title,
                    recipe.category,
                    recipe.ingredients.joinToString(" ") { "${it.name} ${it.amount}" },
                ).any { it.contains(searchQuery.trim(), ignoreCase = true) })
        }
    }

    if (selectedRecipe == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.recipe_title), style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = {
                        editingRecipe = null
                        editorOpen = true
                    },
                ) {
                    Text(stringResource(R.string.recipe_add))
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.recipe_search)) },
                singleLine = true,
            )
            RecipeCategoryFilter(
                categories = categories,
                selected = categoryFilter,
                onSelect = { categoryFilter = it },
            )
            state.error?.let { error ->
                RecipeErrorMessage(error)
                TextButton(onClick = viewModel::retryLoading) {
                    Text(stringResource(R.string.recipe_retry))
                }
            }
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                state.error != null && state.recipes.isEmpty() -> Text(
                    stringResource(R.string.recipe_unavailable),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.recipes.isEmpty() -> Text(
                    stringResource(R.string.recipe_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                visibleRecipes.isEmpty() -> Text(
                    stringResource(R.string.recipe_no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visibleRecipes, key = Recipe::id) { recipe ->
                        Card(
                            onClick = { selectedRecipeId = recipe.id },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    recipe.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    stringResource(
                                        R.string.recipe_card_summary,
                                        recipe.category,
                                        recipe.servings,
                                        recipe.prepMinutes + recipe.cookMinutes,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    stringResource(R.string.recipe_card_ingredient_count, recipe.ingredients.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        RecipeDetailScreen(
            recipe = selectedRecipe,
            onBack = { selectedRecipeId = null },
            onEdit = {
                editingRecipe = selectedRecipe
                editorOpen = true
            },
            onDelete = { recipePendingDeletion = selectedRecipe },
        )
    }

    if (editorOpen) {
        RecipeEditorDialog(
            recipe = editingRecipe,
            categories = categories,
            isSaving = state.isSaving,
            error = state.error,
            onDismiss = { editorOpen = false },
            onSave = { recipe ->
                coroutineScope.launch {
                    if (viewModel.save(recipe)) {
                        editorOpen = false
                        editingRecipe = null
                    }
                }
            },
        )
    }

    recipePendingDeletion?.let { recipe ->
        AlertDialog(
            onDismissRequest = { recipePendingDeletion = null },
            title = { Text(stringResource(R.string.recipe_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.recipe_delete_prompt, recipe.title))
                    state.error?.let { RecipeErrorMessage(it) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = {
                        coroutineScope.launch {
                            if (viewModel.delete(recipe.id)) {
                                recipePendingDeletion = null
                                selectedRecipeId = null
                            }
                        }
                    },
                ) { Text(stringResource(R.string.recipe_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { recipePendingDeletion = null }) {
                    Text(stringResource(R.string.recipe_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipeCategoryFilter(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selected.ifEmpty { stringResource(R.string.recipe_all_categories) },
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.recipe_category_filter)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.recipe_all_categories)) },
                onClick = {
                    onSelect("")
                    expanded = false
                },
            )
            categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category) },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun RecipeDetailScreen(
    recipe: Recipe,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.recipe_back)) }
        Text(recipe.title, style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(
                R.string.recipe_card_summary,
                recipe.category,
                recipe.servings,
                recipe.prepMinutes + recipe.cookMinutes,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RecipeSection(title = stringResource(R.string.recipe_ingredients_title)) {
            if (recipe.ingredients.isEmpty()) {
                Text(stringResource(R.string.recipe_no_ingredients))
            } else {
                recipe.ingredients.forEach { ingredient ->
                    Text("${ingredient.name}  ${ingredient.amount}")
                }
            }
        }
        RecipeSection(title = stringResource(R.string.recipe_steps_title)) {
            if (recipe.steps.isEmpty()) {
                Text(stringResource(R.string.recipe_no_steps))
            } else {
                recipe.steps.forEach { step ->
                    Text(step)
                }
            }
        }
        if (recipe.note.isNotBlank()) {
            RecipeSection(title = stringResource(R.string.recipe_note_title)) {
                Text(recipe.note)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onEdit) { Text(stringResource(R.string.recipe_edit)) }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.recipe_delete)) }
        }
    }
}

@Composable
private fun RecipeSection(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipeEditorDialog(
    recipe: Recipe?,
    categories: List<String>,
    isSaving: Boolean,
    error: RecipeUiError?,
    onDismiss: () -> Unit,
    onSave: (Recipe) -> Unit,
) {
    var title by remember(recipe?.id) { mutableStateOf(recipe?.title.orEmpty()) }
    var category by remember(recipe?.id) { mutableStateOf(recipe?.category ?: "和食") }
    var servings by remember(recipe?.id) { mutableStateOf((recipe?.servings ?: 2).toString()) }
    var prepMinutes by remember(recipe?.id) { mutableStateOf((recipe?.prepMinutes ?: 0).toString()) }
    var cookMinutes by remember(recipe?.id) { mutableStateOf((recipe?.cookMinutes ?: 0).toString()) }
    var ingredientsText by remember(recipe?.id) {
        mutableStateOf(recipe?.ingredients.orEmpty().joinToString("\n") { "${it.name} | ${it.amount}" })
    }
    var stepsText by remember(recipe?.id) { mutableStateOf(recipe?.steps.orEmpty().joinToString("\n")) }
    var note by remember(recipe?.id) { mutableStateOf(recipe?.note.orEmpty()) }
    var categoryExpanded by remember(recipe?.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = {
            Text(stringResource(if (recipe == null) R.string.recipe_add_title else R.string.recipe_edit_title))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.recipe_form_guide),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.recipe_name_field)) },
                    supportingText = { Text(stringResource(R.string.recipe_name_example)) },
                    singleLine = true,
                    isError = error == RecipeUiError.TITLE_REQUIRED,
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it },
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.recipe_category_field)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                        },
                        modifier = Modifier.fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                    ) {
                        (categories + category).distinct().forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    category = option
                                    categoryExpanded = false
                                },
                            )
                        }
                    }
                }
                NumberField(
                    value = servings,
                    onValueChange = { servings = it },
                    label = stringResource(R.string.recipe_servings_field),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = prepMinutes,
                        onValueChange = { prepMinutes = it },
                        label = stringResource(R.string.recipe_prep_minutes_field),
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = cookMinutes,
                        onValueChange = { cookMinutes = it },
                        label = stringResource(R.string.recipe_cook_minutes_field),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = ingredientsText,
                    onValueChange = { ingredientsText = it },
                    label = { Text(stringResource(R.string.recipe_ingredients_field)) },
                    supportingText = { Text(stringResource(R.string.recipe_ingredients_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it },
                    label = { Text(stringResource(R.string.recipe_steps_field)) },
                    supportingText = { Text(stringResource(R.string.recipe_steps_hint)) },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.recipe_note_field)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) RecipeErrorMessage(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val now = System.currentTimeMillis()
                    val ingredients = ingredientsText.lines()
                        .map(String::trim)
                        .filter(String::isNotEmpty)
                        .map { line ->
                            val parts = line.split("|", limit = 2)
                            RecipeIngredient(parts[0].trim(), parts.getOrElse(1) { "" }.trim())
                        }
                    onSave(
                        Recipe(
                            id = recipe?.id ?: UUID.randomUUID().toString(),
                            title = title,
                            category = category,
                            servings = servings.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            prepMinutes = prepMinutes.toIntOrNull() ?: 0,
                            cookMinutes = cookMinutes.toIntOrNull() ?: 0,
                            ingredients = ingredients,
                            steps = stepsText.lines().map(String::trim).filter(String::isNotEmpty),
                            note = note,
                            createdAt = recipe?.createdAt ?: now,
                            updatedAt = now,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.recipe_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.recipe_cancel)) }
        },
    )
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun RecipeErrorMessage(error: RecipeUiError) {
    val message = when (error) {
        RecipeUiError.TITLE_REQUIRED -> R.string.recipe_error_title_required
        RecipeUiError.DATABASE -> R.string.recipe_error_database
        RecipeUiError.ENCRYPTION -> R.string.recipe_error_encryption
        RecipeUiError.INVALID_DATA -> R.string.recipe_error_invalid_data
    }
    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
}
