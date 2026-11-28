package jp.isakado.shiori.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memos")
data class MemoEntity(
    @PrimaryKey val id: String,
    val iv: ByteArray,
    val ciphertext: ByteArray,
)
