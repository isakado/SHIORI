package jp.isakado.shiori.data.security

import jp.isakado.shiori.data.model.Memo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

internal object MemoPayloadCodec {
    private const val VERSION = 1
    private const val MAX_STRING_BYTES = 1_000_000
    private const val MAX_TAG_COUNT = 1_000

    fun encode(memo: Memo): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { data ->
            data.writeInt(VERSION)
            data.writeString(memo.title)
            data.writeString(memo.content)
            data.writeString(memo.category)
            if (memo.tags.size > MAX_TAG_COUNT) {
                throw IOException("Memo has too many tags.")
            }
            data.writeInt(memo.tags.size)
            memo.tags.forEach { data.writeString(it) }
            data.writeBoolean(memo.isFavorite)
            data.writeLong(memo.createdAt)
            data.writeLong(memo.updatedAt)
        }
        return output.toByteArray()
    }

    fun decode(id: String, payload: ByteArray): Memo =
        DataInputStream(ByteArrayInputStream(payload)).use { data ->
            if (data.readInt() != VERSION) {
                throw IOException("Unsupported memo payload version.")
            }
            val title = data.readString()
            val content = data.readString()
            val category = data.readString()
            val tagCount = data.readInt()
            if (tagCount !in 0..MAX_TAG_COUNT) {
                throw IOException("Invalid memo tag count.")
            }
            val tags = List(tagCount) { data.readString() }
            val isFavorite = data.readBoolean()
            val createdAt = data.readLong()
            val updatedAt = data.readLong()
            if (data.available() != 0) {
                throw IOException("Unexpected data after memo payload.")
            }
            Memo(
                id = id,
                title = title,
                content = content,
                category = category,
                tags = tags,
                isFavorite = isFavorite,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
        }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > MAX_STRING_BYTES) {
            throw IOException("Memo field is too large.")
        }
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        if (size !in 0..MAX_STRING_BYTES) {
            throw IOException("Invalid memo field size.")
        }
        val bytes = ByteArray(size)
        readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }
}
