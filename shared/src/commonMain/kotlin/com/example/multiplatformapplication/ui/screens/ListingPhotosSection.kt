package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.multiplatformapplication.state.PhotoUploader
import com.example.multiplatformapplication.ui.components.JACpotTextField
import com.example.multiplatformapplication.ui.components.PhotoPickerRow
import com.example.multiplatformapplication.ui.components.rememberPhotoPicker

/**
 * Photos part of the Create Listing form: uploaded thumbnails (tap one to make it the cover) and the
 * optional links box. Both feed one list of at most [MAX_PHOTOS]; the cover is posted first.
 */
@Composable
internal fun ListingPhotosSection(
    uploaded: String,
    onUploadedChange: (String) -> Unit,
    links: String,
    onLinksChange: (String) -> Unit,
    cover: String?,
    onCoverChange: (String) -> Unit,
    uploader: PhotoUploader,
    linksError: String?,
) {
    val photos = listingPhotos(uploaded, links)
    val pickPhotos =
        rememberPhotoPicker(maxItems = MAX_PHOTOS) { picked ->
            val space = MAX_PHOTOS - listingPhotos(uploaded, links).size - uploader.inFlight
            picked.take(space).forEach(uploader::add)
        }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text("Photos", style = MaterialTheme.typography.titleMedium)
    PhotoPickerRow(
        photos = orderPhotos(photos, cover),
        pending = uploader.pending,
        canAdd = photos.size + uploader.inFlight < MAX_PHOTOS,
        onAdd = pickPhotos,
        onSetCover = onCoverChange,
        onRemove = { url ->
            // shortcut: a removed or abandoned upload stays in Supabase Storage until a cleanup job exists.
            val uploadedUrls = parsePhotoUrls(uploaded)
            if (url in uploadedUrls) {
                onUploadedChange(joinLines(uploadedUrls - url))
            } else {
                onLinksChange(joinLines(parsePhotoUrls(links) - url))
            }
        },
        onDismissFailed = uploader::dismiss,
    )
    Text(
        "At least 1 photo, up to $MAX_PHOTOS. Tap one to make it the cover.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    JACpotTextField(
        value = links,
        onValueChange = onLinksChange,
        modifier = Modifier.fillMaxWidth(),
        label = "Photo links (optional)",
        maxLines = 5,
        errorText = linksError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
    )
    Text(
        "Or paste photo links, one per line.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
