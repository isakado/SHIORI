package jp.isakado.shiori.data.security

import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MemoCipherTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val cipher = MemoCipher(MemoKeyProvider { key })

    @Test
    fun encryptDecryptRoundTripUsesFreshIv() {
        val plaintext = "private memo text".toByteArray(StandardCharsets.UTF_8)

        val first = cipher.encrypt("memo-1", plaintext)
        val second = cipher.encrypt("memo-1", plaintext)

        assertArrayEquals(plaintext, cipher.decrypt("memo-1", first))
        assertNotEquals(first.iv.toList(), second.iv.toList())
    }

    @Test
    fun decryptionRejectsDifferentRecordId() {
        val payload = cipher.encrypt("memo-1", byteArrayOf(1, 2, 3))

        assertThrows(GeneralSecurityException::class.java) {
            cipher.decrypt("memo-2", payload)
        }
    }
}
