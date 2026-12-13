package com.example.multiplatformapplication.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.multiplatformapplication.state.PickedPhoto
import java.io.File

@Composable
actual fun rememberCameraCapture(
    onCaptured: (PickedPhoto) -> Unit,
    onUnavailable: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val captured by rememberUpdatedState(onCaptured)
    val unavailable by rememberUpdatedState(onUnavailable)
    val hasCamera =
        remember {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        }
    var pending by remember { mutableStateOf<Uri?>(null) }
    val take =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            val target = pending ?: return@rememberLauncherForActivityResult
            if (!saved) return@rememberLauncherForActivityResult
            captured(
                PickedPhoto("camera.jpg") {
                    context.contentResolver.openInputStream(target)?.use { it.readBytes() }
                        ?: ByteArray(0)
                },
            )
        }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                unavailable("Allow camera access to take a photo.")
                return@rememberLauncherForActivityResult
            }
            val uri = cameraUri(context)
            pending = uri
            take.launch(uri)
        }
    return {
        if (!hasCamera) {
            unavailable("Camera is not available on this device.")
        } else if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            val uri = cameraUri(context)
            pending = uri
            take.launch(uri)
        } else {
            ask.launch(Manifest.permission.CAMERA)
        }
    }
}

private fun cameraUri(context: android.content.Context): Uri {
    val dir = File(context.cacheDir, "chat-camera").apply { mkdirs() }
    val file = File(dir, "capture-${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
