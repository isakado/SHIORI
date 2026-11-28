package jp.isakado.shiori.data.model

data class PasswordEntry(
    val id: String,
    val title: String,
    val username: String,
    val password: String,
    val url: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
)
