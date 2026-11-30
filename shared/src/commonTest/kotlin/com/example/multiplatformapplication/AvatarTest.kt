package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.ui.components.avatarUrl
import com.example.multiplatformapplication.ui.components.initials
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AvatarTest {
    private val ada = User(id = "u-1", firstName = "ada", lastName = "Lovelace", email = "ada@johnabbottcollege.net", createdAt = 0)

    @Test
    fun usesOwnPhotoWhenSet() = assertEquals("https://x/p.png", avatarUrl(ada.copy(profilePhotoUrl = "https://x/p.png")))

    @Test
    fun fallsBackToGlyphSeededByIdOnly() {
        val url = avatarUrl(ada.copy(profilePhotoUrl = " "))
        assertEquals("https://api.dicebear.com/11.x/glyphs/png?seed=u-1&size=256", url)
        assertFalse(url.contains("ada", ignoreCase = true))
    }

    @Test
    fun initialsAreUppercaseFirstLetters() = assertEquals("AL", initials(ada))
}
