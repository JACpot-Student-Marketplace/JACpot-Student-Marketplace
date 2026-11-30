package com.example.multiplatformapplication.server

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val EXPIRY_INTERVAL_MILLIS = 10L * 60 * 1000

/** Runs forever: marks requests past their expiry as EXPIRED, which hides them from the active feed. */
suspend fun runExpiryJob(
    store: StudentStore,
    clock: () -> Long = { System.currentTimeMillis() },
) {
    while (true) {
        try {
            store.expireRequests(clock())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A failed pass (Supabase down) must not stop the job; the next pass retries.
            System.err.println("Request expiry pass failed: ${e.message}")
        }
        delay(EXPIRY_INTERVAL_MILLIS)
    }
}
