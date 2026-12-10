package com.example.multiplatformapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.User
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource

private const val AVATAR_SIZE_PX = 256

/**
 * The student's own photo, or a generated DiceBear glyph seeded by user id (not name or email, so
 * nothing identifying leaves the app). PNG because Kamel cannot decode SVG on every target.
 */
internal fun avatarUrl(user: User): String = user.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: generatedAvatarUrl(user)

internal fun generatedAvatarUrl(user: User): String = "https://api.dicebear.com/11.x/glyphs/png?seed=${user.id}&size=$AVATAR_SIZE_PX"

internal fun initials(user: User): String = "${user.firstName.firstOrNull() ?: ""}${user.lastName.firstOrNull() ?: ""}".uppercase()

@Composable
fun Avatar(
    user: User,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = "${user.firstName} ${user.lastName}" },
        contentAlignment = Alignment.Center,
    ) {
        // A broken own-photo link falls back to the generated glyph, not to initials.
        AvatarImage(user, avatarUrl(user), size) { AvatarImage(user, generatedAvatarUrl(user), size) { Initials(user) } }
    }
}

@Composable
private fun AvatarImage(
    user: User,
    url: String,
    size: Dp,
    onFailure: @Composable () -> Unit,
) {
    KamelImage(
        resource = { asyncPainterResource(data = url) },
        contentDescription = null,
        modifier = Modifier.size(size),
        contentScale = ContentScale.Crop,
        onLoading = { Initials(user) },
        // Offline or blocked everywhere: initials keep the screen from looking broken.
        onFailure = { onFailure() },
    )
}

@Composable
private fun Initials(user: User) {
    Text(initials(user), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
