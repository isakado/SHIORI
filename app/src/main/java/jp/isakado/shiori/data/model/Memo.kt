package jp.isakado.shiori.data.model

data class Memo(
    val id: String,
    val title: String,
    val content: String,
    val category: String,
    val tags: List<String>,
    val isFavorite: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)
