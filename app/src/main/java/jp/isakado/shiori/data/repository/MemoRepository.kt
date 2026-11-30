package jp.isakado.shiori.data.repository

import android.database.sqlite.SQLiteException
import jp.isakado.shiori.data.local.MemoDao
import jp.isakado.shiori.data.local.MemoEntity
import jp.isakado.shiori.data.model.Memo
import jp.isakado.shiori.data.security.EncryptedPayload
import jp.isakado.shiori.data.security.MemoCipher
import jp.isakado.shiori.data.security.MemoPayloadCodec
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed class MemoStorageException(message: String, cause: Throwable) : Exception(message, cause) {
    class Encryption(cause: Throwable) : MemoStorageException("Memo encryption failed.", cause)
    class Database(cause: Throwable) : MemoStorageException("Memo database operation failed.", cause)
    class InvalidData(cause: Throwable) : MemoStorageException("Memo data is invalid.", cause)
}

class MemoRepository(
    private val memoDao: MemoDao,
    private val memoCipher: MemoCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun observeMemos(): Flow<List<Memo>> =
        memoDao.observeAll()
            .map { entities ->
                entities.map(::decrypt).sortedWith(
                    compareByDescending<Memo> { it.isFavorite }
                        .thenByDescending { it.updatedAt },
                )
            }
            .catch { error ->
                if (error is SQLiteException) {
                    throw MemoStorageException.Database(error)
                }
                throw error
            }
            .flowOn(ioDispatcher)

    suspend fun save(memo: Memo) = withContext(ioDispatcher) {
        val plaintext = try {
            MemoPayloadCodec.encode(memo)
        } catch (error: IOException) {
            throw MemoStorageException.InvalidData(error)
        }
        val encrypted = try {
            memoCipher.encrypt(memo.id, plaintext)
        } catch (error: GeneralSecurityException) {
            throw MemoStorageException.Encryption(error)
        } finally {
            plaintext.fill(0)
        }
        try {
            memoDao.upsert(
                MemoEntity(
                    id = memo.id,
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
            memoDao.deleteById(id)
        } catch (error: SQLiteException) {
            throw MemoStorageException.Database(error)
        }
    }

    private fun decrypt(entity: MemoEntity): Memo =
        try {
            val plaintext = memoCipher.decrypt(entity.id, EncryptedPayload(entity.iv, entity.ciphertext))
            try {
                MemoPayloadCodec.decode(entity.id, plaintext)
            } finally {
                plaintext.fill(0)
            }
        } catch (error: GeneralSecurityException) {
            throw MemoStorageException.Encryption(error)
        } catch (error: IOException) {
            throw MemoStorageException.InvalidData(error)
        }
}
