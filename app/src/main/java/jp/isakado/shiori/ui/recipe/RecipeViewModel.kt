package jp.isakado.shiori.ui.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import jp.isakado.shiori.data.model.Recipe
import jp.isakado.shiori.data.repository.RecipeRepository
import jp.isakado.shiori.data.repository.RecipeStorageException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RecipeUiError {
    TITLE_REQUIRED,
    DATABASE,
    ENCRYPTION,
    INVALID_DATA,
}

data class RecipeUiState(
    val recipes: List<Recipe> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: RecipeUiError? = null,
)

class RecipeViewModel(
    private val repository: RecipeRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(RecipeUiState())
    val uiState = mutableUiState.asStateFlow()
    private var loadingJob: Job? = null

    init {
        retryLoading()
    }

    fun retryLoading() {
        loadingJob?.cancel()
        mutableUiState.update { it.copy(isLoading = true, error = null) }
        loadingJob = viewModelScope.launch {
            repository.observeRecipes()
                .catch { error ->
                    if (error is RecipeStorageException) {
                        mutableUiState.update {
                            it.copy(isLoading = false, error = error.toUiError())
                        }
                    } else {
                        throw error
                    }
                }
                .collect { recipes ->
                    mutableUiState.update {
                        it.copy(recipes = recipes, isLoading = false, error = null)
                    }
                }
        }
    }

    suspend fun save(recipe: Recipe): Boolean {
        if (recipe.title.isBlank()) {
            mutableUiState.update { it.copy(error = RecipeUiError.TITLE_REQUIRED) }
            return false
        }

        mutableUiState.update { it.copy(isSaving = true, error = null) }
        return try {
            repository.save(
                recipe.copy(
                    title = recipe.title.trim(),
                    category = recipe.category.trim().ifEmpty { "その他" },
                    ingredients = recipe.ingredients.filter { it.name.isNotBlank() }
                        .map { it.copy(name = it.name.trim(), amount = it.amount.trim()) },
                    steps = recipe.steps.map(String::trim).filter(String::isNotEmpty),
                    note = recipe.note.trim(),
                    servings = recipe.servings.coerceAtLeast(1),
                    prepMinutes = recipe.prepMinutes.coerceAtLeast(0),
                    cookMinutes = recipe.cookMinutes.coerceAtLeast(0),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            mutableUiState.update { it.copy(isSaving = false, error = null) }
            retryLoading()
            true
        } catch (error: RecipeStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = error.toUiError())
            }
            false
        }
    }

    suspend fun delete(id: String): Boolean {
        mutableUiState.update { it.copy(isSaving = true, error = null) }
        return try {
            repository.delete(id)
            mutableUiState.update { it.copy(isSaving = false, error = null) }
            retryLoading()
            true
        } catch (error: RecipeStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = error.toUiError())
            }
            false
        }
    }

    private fun RecipeStorageException.toUiError(): RecipeUiError =
        when (this) {
            is RecipeStorageException.Encryption -> RecipeUiError.ENCRYPTION
            is RecipeStorageException.Database -> RecipeUiError.DATABASE
            is RecipeStorageException.InvalidData -> RecipeUiError.INVALID_DATA
        }
}

class RecipeViewModelFactory(
    private val repository: RecipeRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(RecipeViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel type: ${modelClass.name}")
        }
        return modelClass.cast(RecipeViewModel(repository))
    }
}
