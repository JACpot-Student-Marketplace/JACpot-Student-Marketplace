package com.example.multiplatformapplication.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js

actual fun createPlatformHttpClient(): HttpClient = HttpClient(Js)

actual fun apiBaseUrl(): String = "https://jacpot-student-marketplace.onrender.com"
