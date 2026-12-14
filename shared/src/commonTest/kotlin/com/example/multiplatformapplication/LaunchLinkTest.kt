package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.ItemCondition
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingCategory
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.navigation.LaunchLink
import com.example.multiplatformapplication.navigation.LaunchTarget
import com.example.multiplatformapplication.navigation.launchResult
import com.example.multiplatformapplication.navigation.parseLaunchLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LaunchLinkTest {
    @Test
    fun readsTheTargetCourseAndResultFlag() {
        assertEquals(
            LaunchLink(LaunchTarget.LISTINGS, "420-5A6-AB", wantsResult = true),
            parseLaunchLink("jacpot://marketplace/listings?course=420-5A6-AB&sendResult=true"),
        )
        assertEquals(LaunchLink(LaunchTarget.VERIFY), parseLaunchLink("jacpot://marketplace/login"))
    }

    @Test
    fun newRequestLinkIsNotTheRequestsFeed() {
        assertEquals(LaunchTarget.NEW_REQUEST, parseLaunchLink("jacpot://marketplace/requests/new?sendResult=true")?.target)
        assertEquals(LaunchTarget.REQUESTS, parseLaunchLink("jacpot://marketplace/requests")?.target)
    }

    @Test
    fun ignoresLinksThatAreNotOurs() {
        assertNull(parseLaunchLink("https://example.com/listings"))
        assertNull(parseLaunchLink("jacpot://marketplace/settings"))
    }

    @Test
    fun listingsResultNamesTheCheapestMatch() {
        val student = User("u1", "Sam", "Lee", "sam@johnabbottcollege.net", createdAt = 0)
        val listings = listOf(listing("Calc book", 4000, "201-NYA"), listing("Used calc book", 2500, "201-nya"), listing("Lamp", 500, null))
        val result = launchResult(LaunchLink(LaunchTarget.LISTINGS, "201-NYA"), student, listings, emptyList())
        assertEquals("2 listing(s) for 201-NYA on JACpot. Cheapest: Used calc book at \$25.", result)
    }

    private fun listing(
        title: String,
        cents: Long,
        course: String?,
    ) = Listing(
        id = title,
        ownerId = "u2",
        title = title,
        description = "",
        category = ListingCategory.entries.first(),
        condition = ItemCondition.entries.first(),
        priceCents = cents,
        courseCode = course,
        createdAt = 0,
        updatedAt = 0,
    )
}
