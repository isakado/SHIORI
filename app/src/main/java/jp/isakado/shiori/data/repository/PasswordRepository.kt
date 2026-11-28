package jp.isakado.shiori.data.repository

import android.database.sqlite.SQLiteException
import jp.isakado.shiori.data.local.PasswordDao
import jp.isakado.shiori.data.local.PasswordEntity
import jp.isakado.shiori.data.model.PasswordEntry
import jp.isakado.shiori.data.security.PasswordCipher
import jp.isakado.shiori.data.security.PasswordPayloadCodec
import jp.isakado.shiori.data.security.EncryptedPayload
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PasswordRepository(
    private val passwordDao: PasswordDao,
    private val passwordCipher: PasswordCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun observeEntries(): Flow<List<PasswordEntry>> =
        passwordDao.observeAll()
            .map { entities -> entities.map(::decrypt).sortedByDescending(PasswordEntry::updatedAt) }
            .catch { error ->
                if (error is SQLiteException) {
                    throw MemoStorageException.Database(error)
                }
                throw error
            }
            .flowOn(ioDispatcher)

    suspend fun save(entry: PasswordEntry) = withContext(ioDispatcher) {
        val plaintext = try {
            PasswordPayloadCodec.encode(entry)
        } catch (error: IOException) {
            throw MemoStorageException.InvalidData(error)
        }
        val encrypted = try {
            passwordCipher.encrypt(entry.id, plaintext)
        } catch (error: GeneralSecurityException) {
            throw MemoStorageException.Encryption(error)
        } finally {
            plaintext.fill(0)
        }
        try {
            passwordDao.upsert(
                PasswordEntity(
                    id = entry.id,
                    iv = encrypted.iv,
                    ciphertext = encrypted.ciphertext,
                ),
            )
        } catch (error: SQLiteException) {
            throw MemoStorageException.Database(error)
        }
    }

    suspend fun delete(id: String) = withContext(ioDispatcher) {
        try {
            passwordDao.deleteById(id)
        } catch (error: SQLiteException) {
            throw MemoStorageException.Database(error)
        }
    }

    private fun decrypt(entity: PasswordEntity): PasswordEntry =
        try {
            val plaintext = passwordCipher.decrypt(
                entity.id,
                EncryptedPayload(entity.iv, entity.ciphertext),
            )
            try {
                PasswordPayloadCodec.decode(entity.id, plaintext)
            } finally {
                plaintext.fill(0)
            }
        } catch (error: GeneralSecurityException) {
            throw MemoStorageException.Encryption(error)
        } catch (error: IOException) {
            throw MemoStorageException.InvalidData(error)
        }
}
