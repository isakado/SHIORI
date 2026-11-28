package jp.isakado.shiori.ui.password

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import jp.isakado.shiori.data.model.PasswordEntry
import jp.isakado.shiori.data.repository.MemoStorageException
import jp.isakado.shiori.data.repository.PasswordRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PasswordUiError {
    TITLE_REQUIRED,
    PASSWORD_REQUIRED,
    ENCRYPTION,
    DATABASE,
    INVALID_DATA,
}

data class PasswordUiState(
    val entries: List<PasswordEntry> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: PasswordUiError? = null,
)

class PasswordViewModel(
    private val repository: PasswordRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(PasswordUiState())
    val uiState = mutableUiState.asStateFlow()
    private var loadingJob: Job? = null

    init {
        retryLoading()
    }

    fun retryLoading() {
        loadingJob?.cancel()
        mutableUiState.update { it.copy(isLoading = true, error = null) }
        loadingJob = viewModelScope.launch {
            repository.observeEntries()
                .catch { error ->
                    if (error is MemoStorageException) {
                        mutableUiState.update {
                            it.copy(isLoading = false, error = error.toUiError())
                        }
                    } else {
                        throw error
                    }
                }
                .collect { entries ->
                    mutableUiState.update {
                        it.copy(entries = entries, isLoading = false, error = null)
                    }
                }
        }
    }

    fun setSearchQuery(query: String) {
        mutableUiState.update { it.copy(searchQuery = query) }
    }

    fun clearError() {
        mutableUiState.update { it.copy(error = null) }
    }

    suspend fun save(entry: PasswordEntry): Boolean {
        if (entry.title.isBlank()) {
            mutableUiState.update { it.copy(error = PasswordUiError.TITLE_REQUIRED) }
            return false
        }
        if (entry.password.isBlank()) {
            mutableUiState.update { it.copy(error = PasswordUiError.PASSWORD_REQUIRED) }
            return false
        }

        mutableUiState.update { it.copy(isSaving = true, error = null) }
        return try {
            val savedEntry = entry.copy(
                title = entry.title.trim(),
                username = entry.username.trim(),
                password = entry.password,
                url = entry.url.trim(),
                note = entry.note.trim(),
                updatedAt = System.currentTimeMillis(),
            )
            repository.save(savedEntry)
            mutableUiState.update { state ->
                val entries = state.entries
                    .filterNot { it.id == savedEntry.id }
                    .plus(savedEntry)
                    .sortedByDescending(PasswordEntry::updatedAt)
                state.copy(entries = entries, isSaving = false, error = null)
            }
            true
        } catch (error: MemoStorageException) {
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
            mutableUiState.update { state ->
                state.copy(
                    entries = state.entries.filterNot { it.id == id },
                    isSaving = false,
                    error = null,
                )
            }
            true
        } catch (error: MemoStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = error.toUiError())
            }
            false
        }
    }

    private fun MemoStorageException.toUiError(): PasswordUiError =
        when (this) {
            is MemoStorageException.Encryption -> PasswordUiError.ENCRYPTION
            is MemoStorageException.Database -> PasswordUiError.DATABASE
            is MemoStorageException.InvalidData -> PasswordUiError.INVALID_DATA
        }
}

class PasswordViewModelFactory(
    private val repository: PasswordRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(PasswordViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel type.")
        }
        @Suppress("UNCHECKED_CAST")
        return PasswordViewModel(repository) as T
    }
}
