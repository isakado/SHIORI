package jp.isakado.shiori.ui.memo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import jp.isakado.shiori.data.model.Memo
import jp.isakado.shiori.data.repository.MemoRepository
import jp.isakado.shiori.data.repository.MemoStorageException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MemoUiError {
    TITLE_REQUIRED,
    ENCRYPTION,
    DATABASE,
    INVALID_DATA,
}

data class MemoUiState(
    val memos: List<Memo> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: MemoUiError? = null,
)

class MemoViewModel(
    private val repository: MemoRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(MemoUiState())
    val uiState = mutableUiState.asStateFlow()
    private var loadingJob: Job? = null

    init {
        retryLoading()
    }

    fun retryLoading() {
        loadingJob?.cancel()
        mutableUiState.update { it.copy(isLoading = true, error = null) }
        loadingJob = viewModelScope.launch {
            repository.observeMemos()
                .catch { error ->
                    if (error is MemoStorageException) {
                        mutableUiState.update {
                            it.copy(isLoading = false, error = error.toUiError())
                        }
                    } else {
                        throw error
                    }
                }
                .collect { memos ->
                    mutableUiState.update {
                        it.copy(memos = memos, isLoading = false, error = null)
                    }
                }
        }
    }

    fun setSearchQuery(query: String) {
        mutableUiState.update { it.copy(searchQuery = query) }
    }

    fun clearError() {
        mutableUiState.update {
            if (it.error == MemoUiError.TITLE_REQUIRED) it.copy(error = null) else it
        }
    }

    suspend fun save(memo: Memo): Boolean {
        if (memo.title.isBlank()) {
            mutableUiState.update { it.copy(error = MemoUiError.TITLE_REQUIRED) }
            return false
        }

        mutableUiState.update { it.copy(isSaving = true, error = null) }
        return try {
            repository.save(
                memo.copy(
                    title = memo.title.trim(),
                    category = memo.category.trim().ifEmpty { "その他" },
                    tags = emptyList(),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            mutableUiState.update { it.copy(isSaving = false, error = null) }
            retryLoading()
            true
        } catch (error: MemoStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = error.toUiError())
            }
            false
        }
    }

    suspend fun setFavorite(memo: Memo, isFavorite: Boolean): Boolean =
        save(memo.copy(isFavorite = isFavorite))

    suspend fun delete(id: String): Boolean {
        mutableUiState.update { it.copy(isSaving = true, error = null) }
        return try {
            repository.delete(id)
            mutableUiState.update { it.copy(isSaving = false, error = null) }
            retryLoading()
            true
        } catch (error: MemoStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = error.toUiError())
            }
            false
        }
    }

    private fun MemoStorageException.toUiError(): MemoUiError =
        when (this) {
            is MemoStorageException.Encryption -> MemoUiError.ENCRYPTION
            is MemoStorageException.Database -> MemoUiError.DATABASE
            is MemoStorageException.InvalidData -> MemoUiError.INVALID_DATA
        }
}

class MemoViewModelFactory(
    private val repository: MemoRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(MemoViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel type: ${modelClass.name}")
        }
        return modelClass.cast(MemoViewModel(repository))
    }
}
