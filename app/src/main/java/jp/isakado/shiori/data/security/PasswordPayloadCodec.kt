package jp.isakado.shiori.data.security

import jp.isakado.shiori.data.model.PasswordEntry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

internal object PasswordPayloadCodec {
    private const val VERSION = 1
    private const val MAX_STRING_BYTES = 1_000_000

    fun encode(entry: PasswordEntry): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { data ->
            data.writeInt(VERSION)
            data.writeString(entry.title)
            data.writeString(entry.username)
            data.writeString(entry.password)
            data.writeString(entry.url)
            data.writeString(entry.note)
            data.writeLong(entry.createdAt)
            data.writeLong(entry.updatedAt)
        }
        return output.toByteArray()
    }

    fun decode(id: String, payload: ByteArray): PasswordEntry =
        DataInputStream(ByteArrayInputStream(payload)).use { data ->
            if (data.readInt() != VERSION) {
                throw IOException("Unsupported password payload version.")
            }
            val entry = PasswordEntry(
                id = id,
                title = data.readString(),
                username = data.readString(),
                password = data.readString(),
                url = data.readString(),
                note = data.readString(),
                createdAt = data.readLong(),
                updatedAt = data.readLong(),
            )
            if (data.available() != 0) {
                throw IOException("Unexpected data after password payload.")
            }
            entry
        }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > MAX_STRING_BYTES) {
            throw IOException("Password field is too large.")
        }
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        if (size !in 0..MAX_STRING_BYTES) {
            throw IOException("Invalid password field size.")
        }
        val bytes = ByteArray(size)
        readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }
}
