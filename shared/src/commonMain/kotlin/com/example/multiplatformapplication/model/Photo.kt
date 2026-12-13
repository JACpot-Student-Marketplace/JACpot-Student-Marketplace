package com.example.multiplatformapplication.model

import kotlinx.serialization.Serializable

/** Largest photo the server accepts. It shrinks what it keeps, so this only limits the upload. */
const val MAX_PHOTO_BYTES = 10 * 1024 * 1024

/** Where an upload is stored. [path] is the segment in POST /uploads/{folder}. */
enum class PhotoFolder(
    val path: String,
) {
    LISTINGS("listings"),
    PROFILES("profiles"),
    CHAT("chat"),
}

/** Server reply to an upload: the public link to save in a listing or profile. */
@Serializable
data class UploadedPhoto(
    val url: String,
)
