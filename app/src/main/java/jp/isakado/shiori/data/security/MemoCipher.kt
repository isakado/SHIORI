package jp.isakado.shiori.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.cert.CertificateException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EncryptedPayload(
    val iv: ByteArray,
    val ciphertext: ByteArray,
)

fun interface MemoKeyProvider {
    fun getOrCreateKey(): SecretKey
}

class MemoCipher(
    private val keyProvider: MemoKeyProvider = AndroidKeyStoreMemoKeyProvider(),
) {
    fun encrypt(id: String, plaintext: ByteArray): EncryptedPayload {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
        cipher.updateAAD(id.toByteArray(StandardCharsets.UTF_8))
        val iv = cipher.iv ?: throw GeneralSecurityException("AES-GCM did not provide an IV.")
        return EncryptedPayload(iv, cipher.doFinal(plaintext))
    }

    fun decrypt(id: String, payload: EncryptedPayload): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyProvider.getOrCreateKey(),
            GCMParameterSpec(TAG_LENGTH_BITS, payload.iv),
        )
        cipher.updateAAD(id.toByteArray(StandardCharsets.UTF_8))
        return cipher.doFinal(payload.ciphertext)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
    }
}

internal class AndroidKeyStoreMemoKeyProvider(
    private val keyAlias: String = KEY_ALIAS,
) : MemoKeyProvider {
    @Synchronized
    override fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE)
        try {
            keyStore.load(null)
        } catch (error: IOException) {
            throw GeneralSecurityException("Unable to load Android Keystore.", error)
        } catch (error: CertificateException) {
            throw GeneralSecurityException("Unable to load Android Keystore.", error)
        }

        val existingKey = keyStore.getKey(keyAlias, null)
        if (existingKey != null) {
            return existingKey as? SecretKey
                ?: throw InvalidKeyException("Stored memo key is not an AES secret key.")
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "shiori.memo.aes_gcm.v1"
        const val KEY_SIZE_BITS = 256
    }
}
