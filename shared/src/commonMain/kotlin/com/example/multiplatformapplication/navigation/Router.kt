package com.example.multiplatformapplication.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.example.multiplatformapplication.auth.AuthController
import com.example.multiplatformapplication.data.mockChatMessages
import com.example.multiplatformapplication.data.mockConversations
import com.example.multiplatformapplication.data.mockRequests
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.validateMessage
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.ui.components.AccountMenu
import com.example.multiplatformapplication.ui.screens.ChatScreen
import com.example.multiplatformapplication.ui.screens.ChatThreadScreen
import com.example.multiplatformapplication.ui.screens.CreateAccountScreen
import com.example.multiplatformapplication.ui.screens.CreateRequestScreen
import com.example.multiplatformapplication.ui.screens.CreateSellItemForm
import com.example.multiplatformapplication.ui.screens.LoginScreen
import com.example.multiplatformapplication.ui.screens.MarketplaceScreen
import com.example.multiplatformapplication.ui.screens.PlaceholderScreen
import com.example.multiplatformapplication.ui.screens.RequestsScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlin.time.Clock

@Serializable
data object LoginScreenKey : NavKey

@Serializable
data object HomeScreenKey : NavKey

@Serializable
data object MarketplaceScreenKey : NavKey

@Serializable
data object RequestsScreenKey : NavKey

@Serializable
data object ChatScreenKey : NavKey

@Serializable
data class ChatThreadScreenKey(
    val conversationId: String,
) : NavKey

@Serializable
data object ProfileScreenKey : NavKey

@Serializable
data object CreateScreenKey : NavKey

@Serializable
data object CreateRequestScreenKey : NavKey

@Serializable
data class EditRequestScreenKey(
    val id: String,
) : NavKey

@Serializable
data object CreateAccountScreenKey : NavKey

val backStackConfig =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(LoginScreenKey::class, LoginScreenKey.serializer())
                    subclass(HomeScreenKey::class, HomeScreenKey.serializer())
                    subclass(MarketplaceScreenKey::class, MarketplaceScreenKey.serializer())
                    subclass(RequestsScreenKey::class, RequestsScreenKey.serializer())
                    subclass(ChatScreenKey::class, ChatScreenKey.serializer())
                    subclass(ChatThreadScreenKey::class, ChatThreadScreenKey.serializer())
                    subclass(ProfileScreenKey::class, ProfileScreenKey.serializer())
                    subclass(CreateScreenKey::class, CreateScreenKey.serializer())
                    subclass(CreateRequestScreenKey::class, CreateRequestScreenKey.serializer())
                    subclass(EditRequestScreenKey::class, EditRequestScreenKey.serializer())
                    subclass(CreateAccountScreenKey::class, CreateAccountScreenKey.serializer())
                }
            }
    }

val LocalNavigator =
    compositionLocalOf<Navigator> {
        error("No Navigator found! Wrap your UI with CompositionLocalProvider.")
    }

val LocalAuth =
    compositionLocalOf<AuthController> {
        error("No AuthController found! Wrap your UI with CompositionLocalProvider.")
    }

@Composable
fun Router() {
    val auth = LocalAuth.current
    val start = if (auth.session == null) LoginScreenKey else HomeScreenKey
    val backStack = rememberNavBackStack(backStackConfig, start)
    val navigator = remember(backStack) { Navigator(backStack) }
    val listings = LocalListings.current
    val requests = LocalRequests.current
    val sampleNow = remember { Clock.System.now().toEpochMilliseconds() }
    val sampleRequests = remember { mockRequests(sampleNow) }
    val sampleConversations = remember { mockConversations(sampleNow) }
    val chatMessages =
        remember {
            mutableStateMapOf<String, List<Message>>().apply {
                mockChatMessages(sampleNow).groupBy { it.conversationId }.forEach { (id, thread) ->
                    put(id, thread)
                }
            }
        }
    val nextSentNumber = remember { mutableIntStateOf(1) }
    val viewerId = listings.currentUserId
    val sendMessage = { conversationId: String, body: String ->
        val message =
            Message(
                id = "sent-${nextSentNumber.intValue}",
                conversationId = conversationId,
                senderId = viewerId,
                body = body,
                createdAt = Clock.System.now().toEpochMilliseconds(),
            )
        if (validateMessage(message) == null) {
            nextSentNumber.intValue += 1
            chatMessages[conversationId] = chatMessages[conversationId].orEmpty() + message
        }
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        Column(Modifier.fillMaxSize()) {
            if (auth.session != null) AccountMenu()
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onBack = { navigator.pop() },
                entryProvider =
                    entryProvider {
                        entry<LoginScreenKey> { LoginScreen() }
                        entry<HomeScreenKey> { Shell(HomeScreenKey, navigator) { PlaceholderScreen("Home") } }
                        entry<MarketplaceScreenKey> {
                            Shell(MarketplaceScreenKey, navigator) { MarketplaceScreen() }
                        }
                        entry<RequestsScreenKey> {
                            Shell(RequestsScreenKey, navigator) {
                                LaunchedEffect(Unit) { requests.refresh() }
                                RequestsScreen(
                                    requests = requests.requests,
                                    currentUserId = auth.session?.user?.id,
                                    error = requests.error,
                                    onPostRequest = { navigator.navigate(CreateRequestScreenKey) },
                                    onEdit = { navigator.navigate(EditRequestScreenKey(it.id)) },
                                    onClose = { requests.close(it.id) },
                                    onMarkFulfilled = { requests.markFulfilled(it.id) },
                                    onDelete = { requests.delete(it.id) },
                                )
                            }
                        }
                        entry<ChatScreenKey> {
                            Shell(ChatScreenKey, navigator) {
                                ChatScreen(
                                    conversations = sampleConversations,
                                    messages = chatMessages,
                                    listings = listings.listings,
                                    requests = sampleRequests + requests.requests,
                                    viewerId = viewerId,
                                    onOpen = { id -> navigator.navigate(ChatThreadScreenKey(id)) },
                                )
                            }
                        }
                        entry<ChatThreadScreenKey> { key ->
                            ChatThreadScreen(
                                conversation = sampleConversations.firstOrNull { it.id == key.conversationId },
                                messages = chatMessages[key.conversationId].orEmpty(),
                                listings = listings.listings,
                                requests = sampleRequests + requests.requests,
                                viewerId = viewerId,
                                onSend = { body -> sendMessage(key.conversationId, body) },
                                onBack = { navigator.pop() },
                            )
                        }
                        entry<CreateRequestScreenKey> {
                            CreateRequestScreen(
                                onSubmit = { requests.create(it) { navigator.pop() } },
                                error = requests.error,
                            )
                        }
                        entry<EditRequestScreenKey> { key ->
                            val request = requests.requests.firstOrNull { it.id == key.id }
                            // The list is refetched when the feed opens; if it is gone (deleted elsewhere) go back.
                            if (request == null) {
                                LaunchedEffect(Unit) { navigator.pop() }
                            } else {
                                CreateRequestScreen(
                                    onSubmit = { requests.update(key.id, it) { navigator.pop() } },
                                    error = requests.error,
                                    editing = request,
                                )
                            }
                        }
                        entry<CreateAccountScreenKey> {
                            CreateAccountScreen()
                        }
                        entry<ProfileScreenKey> { Shell(ProfileScreenKey, navigator) { PlaceholderScreen("Profile") } }
                        entry<CreateScreenKey> {
                            CreateSellItemForm(onCreated = {
                                navigator.popUntil(HomeScreenKey)
                                navigator.navigate(MarketplaceScreenKey)
                            })
                        }
                    },
            )
        }
    }
}

// Tabs sit one level above Home: switching pops back to Home first so the back stack never grows.
@Composable
private fun Shell(
    current: NavKey,
    navigator: Navigator,
    content: @Composable () -> Unit,
) = AdaptiveNavigation(
    selected = current,
    onSelect = { key ->
        if (key != current) {
            navigator.popUntil(HomeScreenKey)
            if (key != HomeScreenKey) navigator.navigate(key)
        }
    },
    content = content,
)
