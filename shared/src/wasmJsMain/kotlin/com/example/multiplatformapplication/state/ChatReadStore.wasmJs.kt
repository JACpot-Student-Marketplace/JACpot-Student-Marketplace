package com.example.multiplatformapplication.state

import kotlinx.browser.localStorage

private const val KEY = "jacpot.chat-read"

actual fun createChatReadStore(): ChatReadStore =
    StringChatReadStore(
        read = { localStorage.getItem(KEY) },
        write = { localStorage.setItem(KEY, it) },
    )
