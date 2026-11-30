package jp.isakado.shiori.data.security

import jp.isakado.shiori.data.model.Recipe
import jp.isakado.shiori.data.model.RecipeIngredient
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

internal object RecipePayloadCodec {
    private const val VERSION = 1
    private const val MAX_STRING_BYTES = 1_000_000
    private const val MAX_LIST_ITEMS = 10_000

    fun encode(recipe: Recipe): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { data ->
            data.writeInt(VERSION)
            data.writeString(recipe.title)
            data.writeString(recipe.category)
            data.writeInt(recipe.servings)
            data.writeInt(recipe.prepMinutes)
            data.writeInt(recipe.cookMinutes)
            data.writeList(recipe.ingredients) { ingredient ->
                writeString(ingredient.name)
                writeString(ingredient.amount)
            }
            data.writeList(recipe.steps) { step -> writeString(step) }
            data.writeString(recipe.note)
            data.writeLong(recipe.createdAt)
            data.writeLong(recipe.updatedAt)
        }
        return output.toByteArray()
    }

    fun decode(id: String, payload: ByteArray): Recipe =
        DataInputStream(ByteArrayInputStream(payload)).use { data ->
            if (data.readInt() != VERSION) {
                throw IOException("Unsupported recipe payload version.")
            }
            val title = data.readString()
            val category = data.readString()
            val servings = data.readInt()
            val prepMinutes = data.readInt()
            val cookMinutes = data.readInt()
            val ingredients = data.readList {
                RecipeIngredient(readString(), readString())
            }
            val steps = data.readList { readString() }
            val note = data.readString()
            val createdAt = data.readLong()
            val updatedAt = data.readLong()
            if (data.available() != 0) {
                throw IOException("Unexpected data after recipe payload.")
            }
            Recipe(
                id = id,
                title = title,
                category = category,
                servings = servings,
                prepMinutes = prepMinutes,
                cookMinutes = cookMinutes,
                ingredients = ingredients,
                steps = steps,
                note = note,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
        }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > MAX_STRING_BYTES) {
            throw IOException("Recipe field is too large.")
        }
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        if (size !in 0..MAX_STRING_BYTES) {
            throw IOException("Invalid recipe field size.")
        }
        val bytes = ByteArray(size)
        readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun <T> DataOutputStream.writeList(items: List<T>, writeItem: DataOutputStream.(T) -> Unit) {
        if (items.size > MAX_LIST_ITEMS) {
            throw IOException("Recipe has too many list items.")
        }
        writeInt(items.size)
        items.forEach { writeItem(it) }
    }

    private fun <T> DataInputStream.readList(readItem: DataInputStream.() -> T): List<T> {
        val count = readInt()
        if (count !in 0..MAX_LIST_ITEMS) {
            throw IOException("Invalid recipe list size.")
        }
        return List(count) { readItem() }
    }
}
