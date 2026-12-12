package com.example.multiplatformapplication.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.model.MAX_PHOTO_BYTES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A photo the student picked. [read] loads its bytes only when the upload starts. */
class PickedPhoto(
    val name: String,
    val read: suspend () -> ByteArray,
)

/** A picked photo that is still uploading, or failed with [error]. Finished uploads leave the list. */
data class PendingPhoto(
    val id: Int,
    val name: String,
    val error: String? = null,
)

/**
 * Uploads picked photos in the background. Finished links go to [onUploaded] so the screen can keep them
 * in saveable state; only in-flight and failed photos live here.
 */
class PhotoUploader(
    private val scope: CoroutineScope,
    private val upload: suspend (bytes: ByteArray, fileName: String) -> String,
    private val onUploaded: (url: String) -> Unit,
) {
    var pending: List<PendingPhoto> by mutableStateOf(emptyList())
        private set

    val inFlight: Int get() = pending.count { it.error == null }

    val uploading: Boolean get() = inFlight > 0

    private var nextId = 0

    fun add(photo: PickedPhoto) {
        val entry = PendingPhoto(nextId++, photo.name)
        pending = pending + entry
        scope.launch {
            val error = uploadOrError(photo)
            pending =
                if (error == null) {
                    pending.filterNot { it.id == entry.id }
                } else {
                    pending.map { if (it.id == entry.id) it.copy(error = error) else it }
                }
        }
    }

    fun dismiss(id: Int) {
        pending = pending.filterNot { it.id == id }
    }

    /** Null when the upload worked; otherwise a short message that fits on a thumbnail. */
    private suspend fun uploadOrError(photo: PickedPhoto): String? =
        try {
            val bytes = photo.read()
            if (bytes.size > MAX_PHOTO_BYTES) {
                "Over 10 MB."
            } else {
                onUploaded(upload(bytes, photo.name))
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            e.message ?: "Upload failed."
        } catch (_: Throwable) {
            "Upload failed. Try again."
        }
}
