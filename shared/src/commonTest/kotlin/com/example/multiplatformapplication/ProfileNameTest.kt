package com.example.multiplatformapplication

import com.example.multiplatformapplication.ui.screens.validateName
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProfileNameTest {
    @Test
    fun acceptsBothNames() = assertFalse(validateName("Ada", "Lovelace").any)

    @Test
    fun rejectsBlankNames() {
        assertTrue(validateName(" ", "Lovelace").firstName != null)
        assertTrue(validateName("Ada", "").lastName != null)
    }
}
