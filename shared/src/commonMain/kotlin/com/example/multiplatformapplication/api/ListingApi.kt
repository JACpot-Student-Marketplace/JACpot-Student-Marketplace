package com.example.multiplatformapplication.api

import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.NewListing
import com.example.multiplatformapplication.model.User

/** The listing calls the marketplace makes. */
interface ListingApi {
    suspend fun users(): List<User>

    suspend fun listings(): List<Listing>

    suspend fun createListing(listing: NewListing): Listing

    suspend fun updateListing(
        id: String,
        listing: NewListing,
    ): Listing

    suspend fun setListingStatus(
        id: String,
        status: ListingStatus,
    ): Listing

    suspend fun deleteListing(id: String)
}
