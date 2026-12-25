package dev.naison.crossfin.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json

class SecretTest {
    private data class Holder(val name: String, val token: Secret)

    @Test
    fun aSecretIsNeverPrinted() {
        val secret = Secret("abc123")
        assertEquals("Secret", secret.toString())
        assertEquals("token Secret", "token $secret")
        assertEquals("Holder(name=n, token=Secret)", Holder("n", secret).toString())
        assertEquals("[Secret]", listOf(secret).toString())
        assertEquals("abc123", secret.reveal())
    }

    @Test
    fun aSecretIsSavedAsItsText() {
        assertEquals("\"abc123\"", Json.encodeToString(Secret("abc123")))
        assertEquals(Secret("abc123"), Json.decodeFromString<Secret>("\"abc123\""))
    }
}
