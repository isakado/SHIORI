package jp.isakado.shiori.data.repository

import android.database.sqlite.SQLiteException
import jp.isakado.shiori.data.local.ReminderDao
import jp.isakado.shiori.data.local.ReminderEntity
import jp.isakado.shiori.data.model.Reminder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed class ReminderStorageException(message: String, cause: Throwable) :
    Exception(message, cause) {
    class Database(cause: Throwable) : ReminderStorageException(
        "Reminder database operation failed.",
        cause,
    )
}

class ReminderRepository(
    private val reminderDao: ReminderDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun observeReminders(): Flow<List<Reminder>> =
        reminderDao.observeAll()
            .map { entities -> entities.map(::toModel).sortedWith(
                compareBy<Reminder> { it.isCompleted }.thenBy { it.dueAt },
            ) }
            .catch { error ->
                if (error is SQLiteException) {
                    throw ReminderStorageException.Database(error)
                }
                throw error
            }
            .flowOn(ioDispatcher)

    suspend fun save(reminder: Reminder) = withContext(ioDispatcher) {
        try {
            reminderDao.upsert(
                ReminderEntity(
                    id = reminder.id,
                    title = reminder.title,
                    dueAt = reminder.dueAt,
                    note = reminder.note,
                    isCompleted = reminder.isCompleted,
                    createdAt = reminder.createdAt,
                    updatedAt = reminder.updatedAt,
                ),
            )
        } catch (error: SQLiteException) {
            throw ReminderStorageException.Database(error)
        }
    }

    suspend fun delete(id: String) = withContext(ioDispatcher) {
        try {
            reminderDao.deleteById(id)
        } catch (error: SQLiteException) {
            throw ReminderStorageException.Database(error)
        }
    }

    private fun toModel(entity: ReminderEntity) = Reminder(
        id = entity.id,
        title = entity.title,
        dueAt = entity.dueAt,
        note = entity.note,
        isCompleted = entity.isCompleted,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
    )
}
