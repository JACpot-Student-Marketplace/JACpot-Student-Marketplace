package com.example.multiplatformapplication.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

actual fun createPlatformHttpClient(): HttpClient = HttpClient(CIO)

actual fun apiBaseUrl(): String = "https://jacpot-student-marketplace.onrender.com"
