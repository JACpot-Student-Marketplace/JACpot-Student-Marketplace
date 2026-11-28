package com.example.multiplatformapplication.state

import androidx.compose.runtime.staticCompositionLocalOf

val LocalRequests =
    staticCompositionLocalOf<RequestsViewModel> {
        error("No RequestsViewModel found! Provide it in App().")
    }
