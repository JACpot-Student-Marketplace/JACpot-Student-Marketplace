package com.example.multiplatformapplication.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.example.multiplatformapplication.state.PickedPhoto

@Composable
@Suppress("UNUSED_PARAMETER")
actual fun rememberCameraCapture(
    onCaptured: (PickedPhoto) -> Unit,
    onUnavailable: (String) -> Unit,
): () -> Unit {
    val unavailable by rememberUpdatedState(onUnavailable)
    return { unavailable("Camera is available on your phone.") }
}
