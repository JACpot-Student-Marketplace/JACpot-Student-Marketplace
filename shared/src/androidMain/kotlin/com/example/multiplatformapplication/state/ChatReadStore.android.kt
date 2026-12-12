package com.example.multiplatformapplication.state

import android.content.Context

private const val PREFS = "jacpot.chat-read"
private const val KEY = "cursors"

private var appContext: Context? = null

fun installChatReadStore(context: Context) {
    appContext = context.applicationContext
}

actual fun createChatReadStore(): ChatReadStore {
    val context = appContext ?: return MemoryChatReadStore()
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    return StringChatReadStore(
        read = { prefs.getString(KEY, null) },
        write = { value -> prefs.edit().putString(KEY, value).apply() },
    )
}
