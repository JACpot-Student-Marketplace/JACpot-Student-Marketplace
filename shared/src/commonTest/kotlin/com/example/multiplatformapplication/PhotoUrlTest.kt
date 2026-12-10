package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.validatePhotoUrl
import kotlin.test.Test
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
}
