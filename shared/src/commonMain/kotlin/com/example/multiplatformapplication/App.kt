package com.example.multiplatformapplication

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.multiplatformapplication.auth.AuthController
import com.example.multiplatformapplication.auth.createSessionStore
import com.example.multiplatformapplication.navigation.LocalAuth
import com.example.multiplatformapplication.navigation.Router
import com.example.multiplatformapplication.state.ChatViewModel
import com.example.multiplatformapplication.state.ListingsViewModel
import com.example.multiplatformapplication.state.LocalChat
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.state.RequestsViewModel
import com.example.multiplatformapplication.state.createChatReadStore
import com.example.multiplatformapplication.ui.theme.JACpotTheme

@Composable
@Preview
fun App() {
    val auth = remember { AuthController(createSessionStore()) }
    val listings = viewModel { ListingsViewModel(auth.api, currentUserId = { auth.session?.user?.id }) }
    val requests = viewModel { RequestsViewModel(auth.api) }
    val chat = viewModel { ChatViewModel(auth.api, readStore = createChatReadStore()) }
    JACpotTheme {
        CompositionLocalProvider(
            LocalListings provides listings,
            LocalRequests provides requests,
            LocalChat provides chat,
            LocalAuth provides auth,
        ) {
            // Nothing else paints the theme background.
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Router()
            }
        }
    }
}
