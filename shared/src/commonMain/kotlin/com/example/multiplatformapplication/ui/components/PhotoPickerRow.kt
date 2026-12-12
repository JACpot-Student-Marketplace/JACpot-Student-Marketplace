package com.example.multiplatformapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.state.PendingPhoto

private val TILE_SIZE = 96.dp

/**
 * Thumbnails for a listing's photos, then any uploads still in progress. [photos] is already in posting
 * order, so the first one is tagged as the cover. Tapping a photo asks for it to become the cover.
 */
@Composable
fun PhotoPickerRow(
    photos: List<String>,
    pending: List<PendingPhoto>,
    canAdd: Boolean,
    onAdd: () -> Unit,
    onSetCover: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismissFailed: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (photos.isNotEmpty() || pending.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                photos.forEachIndexed { index, url ->
                    PhotoTile(url, isCover = index == 0, onClick = { onSetCover(url) }, onRemove = { onRemove(url) })
                }
                pending.forEach { photo ->
                    key(photo.id) { PendingTile(photo, onDismiss = { onDismissFailed(photo.id) }) }
                }
            }
        }
        JACpotButton("+ Add photos", onClick = onAdd, style = ButtonStyle.Outlined, enabled = canAdd)
    }
}

@Composable
private fun PhotoTile(
    url: String,
    isCover: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val borderColor = if (isCover) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier
            .size(TILE_SIZE)
            .clip(shape)
            .border(if (isCover) 2.dp else 1.dp, borderColor, shape)
            .clickable(onClickLabel = "Make cover", onClick = onClick),
    ) {
        ListingPhoto(url = url, description = if (isCover) "Cover photo" else "Listing photo")
        if (isCover) HighlightTag("Cover", Modifier.align(Alignment.BottomStart).padding(4.dp))
        RemoveButton(onRemove, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun PendingTile(
    photo: PendingPhoto,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .size(TILE_SIZE)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val error = photo.error
        if (error == null) {
            CircularProgressIndicator(Modifier.size(32.dp))
        } else {
            Text(
                error,
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            RemoveButton(onDismiss, Modifier.align(Alignment.TopEnd))
        }
    }
}

/** Small round X that still gets a 40dp touch area. */
@Composable
private fun RemoveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier.size(40.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
            Icon(Icons.Default.Close, contentDescription = "Remove photo", modifier = Modifier.padding(4.dp).size(16.dp))
        }
    }
}
