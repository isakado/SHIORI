package jp.isakado.shiori.data.security

import jp.isakado.shiori.data.model.Recipe
import jp.isakado.shiori.data.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipePayloadCodecTest {
    @Test
    fun roundTripsAllRecipeFields() {
        val recipe = Recipe(
            id = "recipe-1",
            title = "はじめての肉じゃが",
            category = "和食",
            servings = 2,
            prepMinutes = 10,
            cookMinutes = 25,
            ingredients = listOf(
                RecipeIngredient("じゃがいも", "2個"),
                RecipeIngredient("玉ねぎ", "1個"),
            ),
            steps = listOf("野菜を切る", "鍋で煮る"),
            note = "弱火で煮る",
            createdAt = 100L,
            updatedAt = 200L,
        )

        assertEquals(recipe, RecipePayloadCodec.decode(recipe.id, RecipePayloadCodec.encode(recipe)))
    }
}
