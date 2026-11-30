package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.state.mergeMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class MergeMessageTest {
    @Test
    fun keepsAnExistingMessageAndSortsANewOneByTime() {
        val older = Message("a", "c", "s", "first", 1)
        val newer = Message("b", "c", "s", "second", 2)
        val withNew = mergeMessage(listOf(newer), older)
        assertEquals(listOf(older, newer), withNew)
        assertSame(withNew, mergeMessage(withNew, older))
    }
}
