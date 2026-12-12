package com.example.multiplatformapplication.state

import java.util.prefs.Preferences

actual fun createChatReadStore(): ChatReadStore {
    val prefs = Preferences.userRoot().node("jacpot.chat-read")
    return StringChatReadStore(
        read = { prefs.get("cursors", "").ifBlank { null } },
        write = { value ->
            prefs.put("cursors", value)
            prefs.flush()
        },
    )
}
