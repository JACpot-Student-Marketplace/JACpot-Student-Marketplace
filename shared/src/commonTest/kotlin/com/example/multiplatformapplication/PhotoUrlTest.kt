package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.isOwnChatUpload
import com.example.multiplatformapplication.model.validateMessage
import com.example.multiplatformapplication.model.validatePhotoUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PhotoUrlTest {
    @Test
    fun acceptsHttpLinksAndBlank() {
        assertNull(validatePhotoUrl("https://example.com/a.png"))
        assertNull(validatePhotoUrl("http://example.com/a.png"))
        assertNull(validatePhotoUrl(""))
    }

    @Test
    fun rejectsOtherSchemesAndHugeLinks() {
        assertNotNull(validatePhotoUrl("javascript:alert(1)"))
        assertNotNull(validatePhotoUrl("example.com/a.png"))
        assertNotNull(validatePhotoUrl("https://" + "a".repeat(2000)))
    }

    @Test
    fun aChatPhotoCanStandAloneAndAPastedLinkCannot() {
        val upload = "https://photos.test/chat/ada/11111111-1111-1111-1111-111111111111.jpg"
        assertNull(validateMessage(message(body = "", imageUrl = upload)))
        assertNull(validateMessage(message(body = "See this", imageUrl = upload)))
        assertEquals("Message text is required.", validateMessage(message(body = "  ", imageUrl = null)))
        assertEquals(
            "Send a photo from your camera or gallery.",
            validateMessage(message(body = "", imageUrl = "https://example.com/a.png")),
        )
        val listingPhoto = "https://photos.test/listings/ada/11111111-1111-1111-1111-111111111111.jpg"
        assertEquals(
            "Send a photo from your camera or gallery.",
            validateMessage(message(body = "hi", imageUrl = listingPhoto)),
        )
        assertEquals(true, isOwnChatUpload("https://photos.test/", "ada", upload))
        assertEquals(false, isOwnChatUpload("https://photos.test/", "bob", upload))
    }
}

private fun message(
    body: String,
    imageUrl: String?,
) = Message("m", "c", "ada", body, 1L, imageUrl)
