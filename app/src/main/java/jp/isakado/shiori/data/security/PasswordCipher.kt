package jp.isakado.shiori.data.security

class PasswordCipher(
    private val cipher: MemoCipher = MemoCipher(
        AndroidKeyStoreMemoKeyProvider("shiori.password.aes_gcm.v1"),
    ),
) {
    fun encrypt(id: String, plaintext: ByteArray): EncryptedPayload =
        cipher.encrypt(id, plaintext)

    fun decrypt(id: String, payload: EncryptedPayload): ByteArray =
        cipher.decrypt(id, payload)
}
