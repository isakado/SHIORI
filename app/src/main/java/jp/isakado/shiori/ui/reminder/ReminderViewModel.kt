package jp.isakado.shiori.ui.reminder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import jp.isakado.shiori.data.model.Reminder
import jp.isakado.shiori.data.repository.ReminderRepository
import jp.isakado.shiori.data.repository.ReminderStorageException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ReminderUiError {
    TITLE_REQUIRED,
    DATABASE,
}

data class ReminderUiState(
    val reminders: List<Reminder> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: ReminderUiError? = null,
)

class ReminderViewModel(
    private val repository: ReminderRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ReminderUiState())
    val uiState = mutableUiState.asStateFlow()

    init {
        retryLoading()
    }

    fun retryLoading() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, error = null) }
            repository.observeReminders()
                .catch { error ->
                    mutableUiState.update {
                        it.copy(
                            isLoading = false,
                            error = if (error is ReminderStorageException) {
                                ReminderUiError.DATABASE
                            } else {
                                ReminderUiError.DATABASE
                            },
                        )
                    }
                }
                .collect { reminders ->
                    mutableUiState.update {
                        it.copy(reminders = reminders, isLoading = false, error = null)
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

    suspend fun save(reminder: Reminder): Boolean {
        if (reminder.title.isBlank()) {
            mutableUiState.update { it.copy(error = ReminderUiError.TITLE_REQUIRED) }
            return false
        }
        mutableUiState.update { it.copy(isSaving = true, error = null) }
        return try {
            val saved = reminder.copy(
                title = reminder.title.trim(),
                note = reminder.note.trim(),
                updatedAt = System.currentTimeMillis(),
            )
            repository.save(saved)
            mutableUiState.update { state ->
                state.copy(
                    reminders = (state.reminders.filterNot { it.id == saved.id } + saved)
                        .sortedWith(compareBy<Reminder> { it.isCompleted }.thenBy { it.dueAt }),
                    isSaving = false,
                    error = null,
                )
            }
            true
        } catch (_: ReminderStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = ReminderUiError.DATABASE)
            }
            false
        }
    }

    suspend fun delete(id: String): Boolean =
        try {
            repository.delete(id)
            mutableUiState.update { state ->
                state.copy(
                    reminders = state.reminders.filterNot { it.id == id },
                    isSaving = false,
                )
            }
            true
        } catch (_: ReminderStorageException) {
            mutableUiState.update {
                it.copy(isSaving = false, error = ReminderUiError.DATABASE)
            }
            false
        }
}

class ReminderViewModelFactory(
    private val repository: ReminderRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(ReminderViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel type.")
        }
        @Suppress("UNCHECKED_CAST")
        return ReminderViewModel(repository) as T
    }
}
