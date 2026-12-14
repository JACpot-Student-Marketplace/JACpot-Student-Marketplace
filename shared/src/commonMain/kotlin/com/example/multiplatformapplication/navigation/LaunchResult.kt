package com.example.multiplatformapplication.navigation

import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.RequestStatus
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.formatPrice

/** Sent back once a request opened from the launcher has been posted. */
const val REQUEST_POSTED = "Successfully Requested!"

/** The text sent back to the launcher: who the student is, or what JACpot has for the requested course. */
fun launchResult(
    link: LaunchLink,
    student: User,
    listings: List<Listing>,
    requests: List<Request>,
): String {
    val course = link.courseCode
    val forCourse = course?.let { " for $it" }.orEmpty()
    val matchingListings = listings.filter { course == null || it.courseCode.isCourse(course) }
    val matchingRequests =
        requests.filter { it.status == RequestStatus.ACTIVE && (course == null || it.courseCode.isCourse(course)) }
    return when (link.target) {
        LaunchTarget.VERIFY ->
            "Verified JAC student: ${student.firstName} ${student.lastName} (${student.email}). " +
                "${matchingListings.size} listing(s)$forCourse on JACpot."
        LaunchTarget.LISTINGS -> {
            val cheapest = matchingListings.minByOrNull { it.priceCents }
            "${matchingListings.size} listing(s)$forCourse on JACpot." +
                cheapest?.let { " Cheapest: ${it.title} at ${formatPrice(it.priceCents)}." }.orEmpty()
        }
        LaunchTarget.NEW_REQUEST -> REQUEST_POSTED
        LaunchTarget.REQUESTS -> {
            val newest = matchingRequests.maxByOrNull { it.createdAt }
            "${matchingRequests.size} student request(s)$forCourse on JACpot." +
                newest?.let { " Newest: ${it.title}." }.orEmpty()
        }
    }
}

private fun String?.isCourse(course: String) = this != null && trim().equals(course.trim(), ignoreCase = true)
