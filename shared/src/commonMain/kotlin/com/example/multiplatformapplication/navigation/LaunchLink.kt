package com.example.multiplatformapplication.navigation

import androidx.navigation3.runtime.NavKey

/** Screens a launcher app (Assignment 4) can open. [path] is the part after jacpot://marketplace/. */
enum class LaunchTarget(
    val path: String,
    val screen: NavKey,
) {
    VERIFY("login", HomeScreenKey), // Jaden: JAC Textbook & Course Estimator
    LISTINGS("listings", MarketplaceScreenKey), // Chris
    REQUESTS("requests", RequestsScreenKey), // Luca
    NEW_REQUEST("requests/new", CreateRequestScreenKey), // Luca: App Dev 2 materials page
}

/** A link from a launcher, e.g. jacpot://marketplace/listings?course=420-5A6-AB&sendResult=true */
data class LaunchLink(
    val target: LaunchTarget,
    val courseCode: String? = null,
    val wantsResult: Boolean = false,
)

private const val PREFIX = "jacpot://marketplace/"

/** Null for anything that isn't one of our launcher links, so other links can't move the student around. */
fun parseLaunchLink(uri: String): LaunchLink? {
    if (!uri.startsWith(PREFIX, ignoreCase = true)) return null
    val path = uri.substring(PREFIX.length).substringBefore('?').trim('/')
    val target = LaunchTarget.entries.firstOrNull { it.path.equals(path, ignoreCase = true) } ?: return null
    val params =
        uri
            .substringAfter('?', "")
            .split('&')
            .filter { '=' in it }
            .associate { it.substringBefore('=').lowercase() to it.substringAfter('=').replace('+', ' ').replace("%20", " ") }
    return LaunchLink(
        target = target,
        courseCode = params["course"]?.trim()?.ifEmpty { null },
        wantsResult = params["sendresult"].equals("true", ignoreCase = true),
    )
}
