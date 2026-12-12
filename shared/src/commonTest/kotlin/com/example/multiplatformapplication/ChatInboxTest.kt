package com.example.multiplatformapplication

import com.example.multiplatformapplication.data.isUnseen
import com.example.multiplatformapplication.state.StringChatReadStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatInboxTest {
    @Test
    fun unseenWhenTheCursorIsMissingOrBehind() {
        assertTrue(isUnseen(hasPreview = true, activityAt = 5L, readThrough = null))
        assertTrue(isUnseen(hasPreview = true, activityAt = 5L, readThrough = 4L))
        assertFalse(isUnseen(hasPreview = true, activityAt = 5L, readThrough = 5L))
        assertFalse(isUnseen(hasPreview = true, activityAt = 5L, readThrough = 6L))
        assertFalse(isUnseen(hasPreview = false, activityAt = 5L, readThrough = null))
    }

    @Test
    fun savingOneViewerKeepsTheOther() {
        var raw: String? = null
        val store =
            StringChatReadStore(
                read = { raw },
                write = { raw = it },
            )
        store.save("ada", mapOf("c1" to 3L))
        store.save("bob", mapOf("c2" to 8L))
        assertEquals(3L, store.load("ada")["c1"])
        assertEquals(8L, store.load("bob")["c2"])
    }

    @Test
    fun aBrokenBlobLoadsAsEmpty() {
        val store = StringChatReadStore(read = { "not-json" }, write = {})
        assertTrue(store.load("ada").isEmpty())
    }
}
