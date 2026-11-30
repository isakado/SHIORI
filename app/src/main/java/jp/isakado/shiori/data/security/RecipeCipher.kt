package jp.isakado.shiori.data.security

class RecipeCipher(
    private val cipher: MemoCipher = MemoCipher(
        AndroidKeyStoreMemoKeyProvider("shiori.recipe.aes_gcm.v1"),
    ),
) {
    fun encrypt(id: String, plaintext: ByteArray): EncryptedPayload =
        cipher.encrypt(id, plaintext)

    fun decrypt(id: String, payload: EncryptedPayload): ByteArray =
        cipher.decrypt(id, payload)
}
