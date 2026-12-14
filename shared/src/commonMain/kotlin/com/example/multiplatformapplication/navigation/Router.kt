package com.example.multiplatformapplication.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.example.multiplatformapplication.auth.AuthController
import com.example.multiplatformapplication.data.chatPreview
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.UpdateNameRequest
import com.example.multiplatformapplication.model.UpdatePhotoRequest
import com.example.multiplatformapplication.state.LocalChat
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.ui.components.AccountMenu
import com.example.multiplatformapplication.ui.screens.AboutScreen
import com.example.multiplatformapplication.ui.screens.ChatScreen
import com.example.multiplatformapplication.ui.screens.ChatThreadScreen
import com.example.multiplatformapplication.ui.screens.CreateAccountScreen
import com.example.multiplatformapplication.ui.screens.CreateRequestScreen
import com.example.multiplatformapplication.ui.screens.CreateSellItemForm
import com.example.multiplatformapplication.ui.screens.HomeScreen
import com.example.multiplatformapplication.ui.screens.LoginScreen
import com.example.multiplatformapplication.ui.screens.MarketplaceScreen
import com.example.multiplatformapplication.ui.screens.ProfileScreen
import com.example.multiplatformapplication.ui.screens.RequestsScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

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

@Serializable
data object AboutScreenKey : NavKey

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
                    subclass(AboutScreenKey::class, AboutScreenKey.serializer())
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
    val chat = LocalChat.current
    val viewerId =
        auth.session
            ?.user
            ?.id
            .orEmpty()

    LaunchedEffect(viewerId) {
        if (viewerId.isNotEmpty()) chat.ensureReads(viewerId)
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        LaunchLinkEffect(navigator)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            if (auth.session != null && backStack.lastOrNull() == CreateScreenKey) AccountMenu()
            LauncherBanner()
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onBack = { navigator.pop() },
                entryProvider =
                    entryProvider {
                        entry<LoginScreenKey> { LoginScreen() }
                        entry<HomeScreenKey> {
                            Shell(HomeScreenKey, navigator) {
                                LaunchedEffect(Unit) { listings.refresh() }
                                HomeScreen()
                            }
                        }
                        entry<MarketplaceScreenKey> {
                            Shell(MarketplaceScreenKey, navigator) {
                                LaunchedEffect(Unit) { listings.refresh() }
                                MarketplaceScreen(initialQuery = LaunchLinks.active?.courseCode.orEmpty())
                            }
                        }
                        entry<RequestsScreenKey> {
                            Shell(RequestsScreenKey, navigator) {
                                LaunchedEffect(Unit) {
                                    requests.refresh()
                                    listings.refresh() // poster names
                                }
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
                                LaunchedEffect(Unit) {
                                    chat.refresh()
                                    listings.refresh()
                                    requests.refresh()
                                }
                                DisposableEffect(Unit) {
                                    chat.watchInbox()
                                    onDispose { chat.stopInboxWatch() }
                                }
                                ChatScreen(
                                    conversations = chat.conversations,
                                    messages = chat.messages,
                                    listings = listings.listings,
                                    requests = requests.requests,
                                    users = chat.users,
                                    viewerId = viewerId,
                                    buyRequests = chat.buyRequests,
                                    readThrough = chat.readThrough,
                                    error = chat.error,
                                    onOpen = { id -> navigator.navigate(ChatThreadScreenKey(id)) },
                                    onBack = { navigator.pop() },
                                )
                            }
                        }
                        entry<ChatThreadScreenKey> { key ->
                            LaunchedEffect(key.conversationId) {
                                listings.refresh()
                                requests.refresh()
                            }
                            DisposableEffect(key.conversationId, viewerId) {
                                if (viewerId.isNotEmpty()) chat.ensureReads(viewerId)
                                chat.open(key.conversationId)
                                onDispose { chat.close(key.conversationId) }
                            }
                            val threadMessages = chat.messages[key.conversationId].orEmpty()
                            val threadOffers = chat.buyRequests[key.conversationId].orEmpty()
                            val openConversation = chat.conversations.firstOrNull { it.id == key.conversationId }
                            val openPreview = openConversation?.let { chatPreview(it, threadMessages, threadOffers) }
                            LaunchedEffect(key.conversationId, openPreview?.text, openPreview?.at) {
                                val preview = openPreview ?: return@LaunchedEffect
                                if (preview.text != null) chat.markRead(viewerId, key.conversationId, preview.at)
                            }
                            ChatThreadScreen(
                                conversation = openConversation,
                                messages = threadMessages,
                                listings = listings.listings,
                                requests = requests.requests,
                                users = chat.users,
                                viewerId = viewerId,
                                buyRequests = threadOffers,
                                error = chat.error,
                                peerReadAt =
                                    maxOf(
                                        chat.peerReadAt ?: Long.MIN_VALUE,
                                        openConversation?.let { peerStoredRead(it, viewerId) } ?: Long.MIN_VALUE,
                                    ).takeIf { it != Long.MIN_VALUE },
                                onSend = { body -> chat.send(key.conversationId, body) },
                                onSendBuyRequest = { cents, zone -> chat.sendBuyRequest(key.conversationId, cents, zone) },
                                onAcceptBuyRequest = { offerId -> chat.acceptBuyRequest(key.conversationId, offerId) },
                                onRejectBuyRequest = { offerId -> chat.rejectBuyRequest(key.conversationId, offerId) },
                                onViewMoreItems = {
                                    navigator.popUntil(HomeScreenKey)
                                    navigator.navigate(MarketplaceScreenKey)
                                },
                                onBack = { navigator.pop() },
                            )
                        }
                        entry<CreateRequestScreenKey> {
                            // Matching reads the full listing list; refresh it while the student types their message.
                            LaunchedEffect(Unit) { listings.refresh() }
                            CreateRequestScreen(
                                onSubmit = {
                                    requests.create(it) {
                                        // Opened from the launcher: report back instead of returning to the feed.
                                        val link = LaunchLinks.active
                                        if (link?.target == LaunchTarget.NEW_REQUEST && link.wantsResult) {
                                            LaunchLinks.send(REQUEST_POSTED)
                                        } else {
                                            navigator.pop()
                                        }
                                    }
                                },
                                error = requests.error,
                                listings = listings.activeListings,
                                listingsError = listings.error,
                                currentUserId = auth.session?.user?.id,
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
                        entry<AboutScreenKey> {
                            AboutScreen()
                        }
                        entry<ProfileScreenKey> {
                            Shell(ProfileScreenKey, navigator) {
                                LaunchedEffect(Unit) {
                                    listings.refresh()
                                    requests.refresh()
                                }
                                auth.session?.user?.let {
                                    ProfileScreen(it, onSaveName = { first, last ->
                                        auth.updateUser(auth.api.updateName(UpdateNameRequest(first, last)))
                                    }, onSavePhoto = { url ->
                                        auth.updateUser(auth.api.updatePhoto(UpdatePhotoRequest(url)))
                                    })
                                }
                            }
                        }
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

private fun peerStoredRead(
    conversation: Conversation,
    viewerId: String,
): Long? = if (conversation.buyerId == viewerId) conversation.sellerLastReadAt else conversation.buyerLastReadAt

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
    content = {
        if (current == HomeScreenKey || LocalAuth.current.session == null) {
            content()
        } else {
            Column(Modifier.fillMaxSize()) {
                AccountMenu()
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            }
        }
    },
)
