package com.example.multiplatformapplication.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

actual fun createPlatformHttpClient(): HttpClient = HttpClient(OkHttp)

actual fun apiBaseUrl(): String = "https://jacpot-student-marketplace.onrender.com"
