package jp.isakado.shiori.data.security

import jp.isakado.shiori.data.model.PasswordEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class PasswordPayloadCodecTest {
    @Test
    fun roundTripsPasswordEntry() {
        val entry = PasswordEntry(
            id = "password-1",
            title = "Example",
            username = "user@example.com",
            password = "secret-password",
            url = "https://example.com",
            note = "Personal account",
            createdAt = 100L,
            updatedAt = 200L,
        )

        assertEquals(
            entry,
            PasswordPayloadCodec.decode(entry.id, PasswordPayloadCodec.encode(entry)),
        )
    }
}
