package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.navigation.EditRequestScreenKey
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.ui.components.ListingCard
import com.example.multiplatformapplication.ui.components.ListingDetailsDialog
import com.example.multiplatformapplication.ui.components.RequestCard
import com.example.multiplatformapplication.ui.components.RequestDetailsDialog
import kotlin.time.Clock

private val CARD_WIDTH = 220.dp

/** The signed-in student's own listings and requests, each in a horizontally sliding row. */
@Composable
fun MyPosts(
    userId: String,
    modifier: Modifier = Modifier,
) {
    val listings = LocalListings.current
    val requests = LocalRequests.current
    val navigator = LocalNavigator.current
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val mine = listings.listings.filter { it.ownerId == userId }
    val myRequests = requests.requests.filter { it.ownerId == userId }
    var openListingId by rememberSaveable { mutableStateOf<String?>(null) }
    var openRequestId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Section("Your listings", mine.isEmpty(), "You haven't posted any listings yet.") {
            items(mine, key = { it.id }) { listing ->
                ListingCard(listing, onClick = { openListingId = listing.id }, modifier = Modifier.width(CARD_WIDTH))
            }
        }
        Section("Your requests", myRequests.isEmpty(), "You haven't posted any requests yet.") {
            items(myRequests, key = { it.id }) { request ->
                RequestCard(request, now, onClick = { openRequestId = request.id }, modifier = Modifier.width(CARD_WIDTH))
            }
        }
    }

    // Sold listings stay visible in the row but, as in the marketplace, only active ones open.
    mine.firstOrNull { it.id == openListingId && it.status == ListingStatus.ACTIVE }?.let { listing ->
        ListingDetailsDialog(
            listing = listing,
            seller = listings.seller(listing),
            isOwner = true,
            onDismiss = { openListingId = null },
            onMarkSold = {
                listings.markSold(listing.id)
                openListingId = null
            },
            onDelete = {
                listings.deleteListing(listing.id)
                openListingId = null
            },
        )
    }
    myRequests.firstOrNull { it.id == openRequestId }?.let { request ->
        fun done(action: () -> Unit) {
            openRequestId = null
            action()
        }
        RequestDetailsDialog(
            request = request,
            now = now,
            onDismiss = { openRequestId = null },
            isOwner = true,
            onEdit = { done { navigator.navigate(EditRequestScreenKey(request.id)) } },
            onClose = { done { requests.close(request.id) } },
            onMarkFulfilled = { done { requests.markFulfilled(request.id) } },
            onDelete = { done { requests.delete(request.id) } },
        )
    }
}

@Composable
private fun Section(
    title: String,
    empty: Boolean,
    emptyText: String,
    content: LazyListScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (empty) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val state = rememberLazyListState()
            LazyRow(
                modifier = Modifier.fadeEdges(state),
                state = state,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

private val FADE_WIDTH = 32.dp

/** Fades the row out toward whichever side still has cards to scroll to, instead of a hard cut. */
private fun Modifier.fadeEdges(state: LazyListState): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val fade = FADE_WIDTH.toPx().coerceAtMost(size.width / 2)
        if (state.canScrollBackward) {
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = fade),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (state.canScrollForward) {
            drawRect(
                Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
                topLeft = Offset(size.width - fade, 0f),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }
