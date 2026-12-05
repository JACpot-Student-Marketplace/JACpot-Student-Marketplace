package com.example.multiplatformapplication

import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.ListingApi
import com.example.multiplatformapplication.model.ItemCondition
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingCategory
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.NewListing
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.state.ListingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ListingsViewModelTest {
    @Test
    fun refreshLoadsListingsSellersAndOwnership() =
        runTest {
            val api = FakeListingApi(listOf(row("1", "ada", createdAt = 1), row("2", "bob", status = ListingStatus.SOLD)))
            val viewModel = ListingsViewModel(api, { "ada" }, this)
            viewModel.refresh()
            advanceUntilIdle()

            assertEquals(listOf("1"), viewModel.activeListings.map { it.id })
            val mine = viewModel.findListing("1")!!
            assertEquals("Ada", viewModel.seller(mine)?.firstName)
            assertTrue(viewModel.isOwner(mine))
            assertFalse(viewModel.isOwner(viewModel.findListing("2")!!))
        }

    @Test
    fun createMarkSoldAndDeleteFollowTheServer() =
        runTest {
            val api = FakeListingApi(listOf(row("1", "ada")))
            val viewModel = ListingsViewModel(api, { "ada" }, this)
            viewModel.refresh()
            var done = false
            viewModel.create(NEW) { done = true }
            advanceUntilIdle()
            assertTrue(done)
            assertEquals("Hoodie", viewModel.findListing("new")?.title)

            viewModel.markSold("1")
            advanceUntilIdle()
            assertEquals(ListingStatus.SOLD, viewModel.findListing("1")?.status)
            assertFalse(viewModel.activeListings.any { it.id == "1" })

            viewModel.deleteListing("new")
            advanceUntilIdle()
            assertNull(viewModel.findListing("new"))
        }

    @Test
    fun aServerRefusalShowsItsMessageAndKeepsTheList() =
        runTest {
            val api = FakeListingApi(listOf(row("1", "bob")))
            val viewModel = ListingsViewModel(api, { "ada" }, this)
            viewModel.refresh()
            advanceUntilIdle()
            api.failWith = "Only the owner can change this listing."
            viewModel.deleteListing("1")
            advanceUntilIdle()
            assertEquals("Only the owner can change this listing.", viewModel.error)
            assertEquals(ListingStatus.ACTIVE, viewModel.findListing("1")?.status)
        }
}

private val NEW =
    NewListing(
        title = "Hoodie",
        description = "Size M",
        category = ListingCategory.CLOTHING,
        condition = ItemCondition.GOOD,
        priceCents = 2000,
    )

private fun row(
    id: String,
    ownerId: String,
    status: ListingStatus = ListingStatus.ACTIVE,
    createdAt: Long = 0,
    title: String = "Item $id",
) = Listing(
    id = id,
    ownerId = ownerId,
    title = title,
    description = "d",
    category = ListingCategory.OTHER,
    condition = ItemCondition.GOOD,
    priceCents = 1000,
    status = status,
    createdAt = createdAt,
    updatedAt = createdAt,
)

private class FakeListingApi(
    var rows: List<Listing>,
) : ListingApi {
    var failWith: String? = null

    override suspend fun users() =
        listOf("ada" to "Ada", "bob" to "Bob").map { (id, name) ->
            User(id = id, firstName = name, lastName = "L", email = "$id@johnabbottcollege.net", createdAt = 0)
        }

    override suspend fun listings() = guard { rows }

    override suspend fun createListing(listing: NewListing) = guard { row("new", "ada", title = listing.title) }

    override suspend fun updateListing(
        id: String,
        listing: NewListing,
    ) = guard { rows.first { it.id == id }.copy(title = listing.title) }

    override suspend fun setListingStatus(
        id: String,
        status: ListingStatus,
    ) = guard { rows.first { it.id == id }.copy(status = status) }

    override suspend fun deleteListing(id: String) = guard { }

    private fun <T> guard(block: () -> T): T {
        failWith?.let { throw ApiException(it) }
        return block()
    }
}
