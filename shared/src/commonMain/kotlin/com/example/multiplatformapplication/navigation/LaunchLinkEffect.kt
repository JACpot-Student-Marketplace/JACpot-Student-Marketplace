package com.example.multiplatformapplication.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** Opens the screen a launcher link asked for. When logged out, the Login screen shows first and this waits. */
@Composable
internal fun LaunchLinkEffect(navigator: Navigator) {
    val loggedIn = LocalAuth.current.session != null
    val link = LaunchLinks.pending
    LaunchedEffect(link, loggedIn) {
        if (link == null || !loggedIn) return@LaunchedEffect
        LaunchLinks.take()
        navigator.reset(HomeScreenKey)
        if (link.target.screen != HomeScreenKey) navigator.navigate(link.target.screen)
    }
}
