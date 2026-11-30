package jp.isakado.shiori.data.repository

import android.database.sqlite.SQLiteException
import jp.isakado.shiori.data.local.RecipeDao
import jp.isakado.shiori.data.local.RecipeEntity
import jp.isakado.shiori.data.model.Recipe
import jp.isakado.shiori.data.security.EncryptedPayload
import jp.isakado.shiori.data.security.RecipeCipher
import jp.isakado.shiori.data.security.RecipePayloadCodec
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed class RecipeStorageException(message: String, cause: Throwable) : Exception(message, cause) {
    class Encryption(cause: Throwable) : RecipeStorageException("Recipe encryption failed.", cause)
    class Database(cause: Throwable) : RecipeStorageException("Recipe database operation failed.", cause)
    class InvalidData(cause: Throwable) : RecipeStorageException("Recipe data is invalid.", cause)
}

class RecipeRepository(
    private val recipeDao: RecipeDao,
    private val recipeCipher: RecipeCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun observeRecipes(): Flow<List<Recipe>> =
        recipeDao.observeAll()
            .map { entities -> entities.map(::decrypt).sortedByDescending(Recipe::updatedAt) }
            .catch { error ->
                if (error is SQLiteException) {
                    throw RecipeStorageException.Database(error)
                }
                throw error
            }
            .flowOn(ioDispatcher)

    suspend fun save(recipe: Recipe) = withContext(ioDispatcher) {
        val plaintext = try {
            RecipePayloadCodec.encode(recipe)
        } catch (error: IOException) {
            throw RecipeStorageException.InvalidData(error)
        }
        val encrypted = try {
            recipeCipher.encrypt(recipe.id, plaintext)
        } catch (error: GeneralSecurityException) {
            throw RecipeStorageException.Encryption(error)
        } finally {
            plaintext.fill(0)
        }
        try {
            recipeDao.upsert(
                RecipeEntity(
                    id = recipe.id,
                    iv = encrypted.iv,
                    ciphertext = encrypted.ciphertext,
                ),
            )
        } catch (error: SQLiteException) {
            throw RecipeStorageException.Database(error)
        }
    }

    suspend fun delete(id: String) = withContext(ioDispatcher) {
        try {
            recipeDao.deleteById(id)
        } catch (error: SQLiteException) {
            throw RecipeStorageException.Database(error)
        }
    }

    private fun decrypt(entity: RecipeEntity): Recipe =
        try {
            val plaintext = recipeCipher.decrypt(entity.id, EncryptedPayload(entity.iv, entity.ciphertext))
            try {
                RecipePayloadCodec.decode(entity.id, plaintext)
            } finally {
                plaintext.fill(0)
            }
        } catch (error: GeneralSecurityException) {
            throw RecipeStorageException.Encryption(error)
        } catch (error: IOException) {
            throw RecipeStorageException.InvalidData(error)
        }
}
