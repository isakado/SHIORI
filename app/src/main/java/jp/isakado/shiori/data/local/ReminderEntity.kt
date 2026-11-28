package jp.isakado.shiori.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dueAt: Long,
    val note: String,
    val isCompleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)
