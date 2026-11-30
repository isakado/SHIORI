package jp.isakado.shiori.data.model

data class RecipeIngredient(
    val name: String,
    val amount: String,
)

data class Recipe(
    val id: String,
    val title: String,
    val category: String,
    val servings: Int,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val ingredients: List<RecipeIngredient>,
    val steps: List<String>,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
)
