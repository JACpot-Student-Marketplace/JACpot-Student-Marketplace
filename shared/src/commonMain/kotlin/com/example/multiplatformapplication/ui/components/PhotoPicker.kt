package com.example.multiplatformapplication.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.example.multiplatformapplication.model.PhotoFolder
import com.example.multiplatformapplication.navigation.LocalAuth
import com.example.multiplatformapplication.state.PhotoUploader
import com.example.multiplatformapplication.state.PickedPhoto
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes

/**
 * Opens the platform's own photo picker: the gallery on Android, a file dialog on desktop, the browser's
 * file chooser on web. FileKit is only used in this file, so swapping libraries later touches one place.
 */
@Composable
fun rememberPhotoPicker(
    maxItems: Int,
    onPicked: (List<PickedPhoto>) -> Unit,
): () -> Unit {
    val latest by rememberUpdatedState(onPicked)
    val launcher =
        rememberFilePickerLauncher(type = FileKitType.Image, mode = FileKitMode.Multiple(maxItems)) { files ->
            files?.let { picked -> latest(picked.map { file -> PickedPhoto(file.name) { file.readBytes() } }) }
        }
    return launcher::launch
}

/** A [PhotoUploader] for this screen. Uploads go to [folder] and stop if the screen closes. */
@Composable
fun rememberPhotoUploader(
    folder: PhotoFolder,
    onUploaded: (url: String) -> Unit,
): PhotoUploader {
    val api = LocalAuth.current.api
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onUploaded)
    return remember(api, scope) {
        PhotoUploader(scope, upload = { bytes, name -> api.uploadPhoto(bytes, name, folder) }, onUploaded = { latest(it) })
    }
}

/** Opens the device camera. [onUnavailable] runs when this device cannot, including desktop. */
@Composable
expect fun rememberCameraCapture(
    onCaptured: (PickedPhoto) -> Unit,
    onUnavailable: (String) -> Unit,
): () -> Unit
