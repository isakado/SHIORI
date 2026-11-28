package jp.isakado.shiori.data.security

import jp.isakado.shiori.data.model.Memo
import org.junit.Assert.assertEquals
import org.junit.Test

class MemoPayloadCodecTest {
    @Test
    fun roundTripsAllMemoFields() {
        val memo = Memo(
            id = "memo-1",
            title = "買い物メモ",
            content = "牛乳とパン",
            category = "生活",
            tags = listOf("週末", "食品"),
            isFavorite = true,
            createdAt = 100L,
            updatedAt = 200L,
        )

        assertEquals(memo, MemoPayloadCodec.decode(memo.id, MemoPayloadCodec.encode(memo)))
    }
}
