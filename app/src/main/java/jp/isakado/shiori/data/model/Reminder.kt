package jp.isakado.shiori.data.model

data class Reminder(
    val id: String,
    val title: String,
    val dueAt: Long,
    val note: String,
    val isCompleted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)
