package com.example.multiplatformapplication.ui.screens

import androidx.compose.runtime.Composable
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.NewConversation
import com.example.multiplatformapplication.navigation.ChatThreadScreenKey
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.state.LocalChat
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.ui.components.ListingDetailsDialog

/**
 * Shows the details dialog for [listingId] with the owner and buyer actions wired up, so every
 * feed that opens a listing behaves the same. Shows nothing if the listing is gone or no longer active.
 */
@Composable
internal fun ListingDetailsHost(
    listingId: String?,
    onClose: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val listings = LocalListings.current
    val chat = LocalChat.current
    val listing =
        listingId
            ?.let { listings.findListing(it) }
            ?.takeIf { it.status == ListingStatus.ACTIVE }
            ?: return

    ListingDetailsDialog(
        listing = listing,
        seller = listings.seller(listing),
        isOwner = listings.isOwner(listing),
        onDismiss = onClose,
        onMarkSold = {
            listings.markSold(listing.id)
            onClose()
        },
        onDelete = {
            listings.deleteListing(listing.id)
            onClose()
        },
        onMessageSeller = {
            chat.start(NewConversation(listingId = listing.id)) { conversation ->
                onClose()
                navigator.navigate(ChatThreadScreenKey(conversation.id))
            }
        },
        opening = chat.opening,
        error = if (listings.isOwner(listing)) null else chat.error,
    )
}
