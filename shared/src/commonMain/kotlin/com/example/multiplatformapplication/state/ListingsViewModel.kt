package com.example.multiplatformapplication.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.ListingApi
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.NewListing
import com.example.multiplatformapplication.model.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Listings as the server has them. Owner actions call the API first and update the list from its answer. */
class ListingsViewModel(
    private val api: ListingApi,
    private val currentUserId: () -> String? = { null },
    scope: CoroutineScope? = null,
) : ViewModel() {
    private val workScope = scope ?: viewModelScope

    var listings: List<Listing> by mutableStateOf(emptyList())
        private set

    var users: List<User> by mutableStateOf(emptyList())
        private set

    var error: String? by mutableStateOf(null)
        private set

    val activeListings: List<Listing>
        get() = listings.filter { it.status == ListingStatus.ACTIVE }.sortedByDescending { it.createdAt }

    fun findListing(id: String): Listing? = listings.firstOrNull { it.id == id }

    fun seller(listing: Listing): User? = users.firstOrNull { it.id == listing.ownerId }

    fun isOwner(listing: Listing): Boolean = listing.ownerId == currentUserId()

    fun refresh() =
        call {
            listings = api.listings()
            users = api.users()
        }

    fun create(
        listing: NewListing,
        onDone: () -> Unit,
    ) = call {
        listings = listOf(api.createListing(listing)) + listings
        onDone()
    }

    fun update(
        id: String,
        listing: NewListing,
        onDone: () -> Unit,
    ) = call {
        replace(api.updateListing(id, listing))
        onDone()
    }

    fun markSold(id: String) = call { replace(api.setListingStatus(id, ListingStatus.SOLD)) }

    fun deleteListing(id: String) =
        call {
            api.deleteListing(id)
            listings = listings.filterNot { it.id == id }
        }

    fun dismissError() {
        error = null
    }

    private fun replace(updated: Listing) {
        listings = listings.map { if (it.id == updated.id) updated else it }
    }

    private fun call(block: suspend () -> Unit) {
        workScope.launch {
            error = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (_: Throwable) {
                error = "Could not reach JACpot. Try again."
            }
        }
    }
}
