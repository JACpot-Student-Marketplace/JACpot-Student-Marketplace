package com.example.multiplatformapplication

import com.example.multiplatformapplication.auth.restoreSession
import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.User
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RestoreSessionTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val now = 1_700_000_000_000L

    private fun payload(expiresAt: Long) =
        json.encodeToString(
            AuthResponse(
                token = "token-1",
                expiresAt = expiresAt,
                user =
                    User(
                        id = "student-1",
                        firstName = "Ada",
                        lastName = "Lovelace",
                        email = "ada@johnabbottcollege.net",
                        createdAt = now,
                    ),
            ),
        )

    @Test
    fun validSessionIsRestored() {
        val restored = restoreSession(payload(now + 1), now, json)

        assertEquals("token-1", restored?.token)
        assertEquals("Ada", restored?.user?.firstName)
        assertEquals("ada@johnabbottcollege.net", restored?.user?.email)
    }

    @Test
    fun blankCorruptAndExpiredSessionsAreDropped() {
        assertNull(restoreSession(null, now, json))
        assertNull(restoreSession("   ", now, json))
        assertNull(restoreSession("{not json", now, json))
        assertNull(restoreSession(payload(now), now, json))
        assertNull(restoreSession(payload(now - 1), now, json))
    }
}
