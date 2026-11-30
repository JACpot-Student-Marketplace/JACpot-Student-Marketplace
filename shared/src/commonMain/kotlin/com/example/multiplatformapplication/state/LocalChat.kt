package com.example.multiplatformapplication.state

import androidx.compose.runtime.staticCompositionLocalOf

val LocalChat =
    staticCompositionLocalOf<ChatViewModel> {
        error("No ChatViewModel found! Provide it in App().")
    }
