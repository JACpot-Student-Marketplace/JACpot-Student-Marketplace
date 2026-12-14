package com.example.multiplatformapplication.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The launcher link JACpot was opened with. MainActivity passes links to [open] and sets [reply];
 * web and desktop never do, so everything here stays idle on those platforms.
 */
object LaunchLinks {
    /** A link whose screen isn't open yet, e.g. while the student still has to log in. */
    var pending: LaunchLink? by mutableStateOf(null)
        private set

    /** The link that opened the current screen. The banner shows while it wants a result. */
    var active: LaunchLink? by mutableStateOf(null)
        private set

    /** Sends a result back to the launcher and closes JACpot. */
    var reply: ((result: String) -> Unit)? = null

    fun open(uri: String) {
        pending = parseLaunchLink(uri) ?: return
        active = null
    }

    /** Called once the link's screen is open: [pending] becomes [active]. */
    fun take(): LaunchLink? {
        val link = pending ?: return null
        pending = null
        active = link
        return link
    }

    fun send(result: String) {
        active = null
        reply?.invoke(result)
    }

    fun dismiss() {
        active = null
    }
}
