package com.example.multiplatformapplication.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.data.chatHeader
import com.example.multiplatformapplication.data.chatListingPhotoUrl
import com.example.multiplatformapplication.data.chatPreview
import com.example.multiplatformapplication.data.conversationsByRecentMessage
import com.example.multiplatformapplication.data.isUnseen
import com.example.multiplatformapplication.data.studentName
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.PhotoFolder
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.formatTimeAgo
import com.example.multiplatformapplication.model.validateMessage
import com.example.multiplatformapplication.navigation.EditRequestScreenKey
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.ui.components.Avatar
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.BuyRequestCard
import com.example.multiplatformapplication.ui.components.BuyRequestComposer
import com.example.multiplatformapplication.ui.components.JACpotButton
import com.example.multiplatformapplication.ui.components.ListingDetailsDialog
import com.example.multiplatformapplication.ui.components.RequestDetailsDialog
import com.example.multiplatformapplication.ui.components.rememberCameraCapture
import com.example.multiplatformapplication.ui.components.rememberPhotoPicker
import com.example.multiplatformapplication.ui.components.rememberPhotoUploader
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Clock

@Composable
fun ChatScreen(
    conversations: List<Conversation>,
    messages: Map<String, List<Message>>,
    listings: List<Listing>,
    requests: List<Request>,
    users: List<User>,
    viewerId: String,
    buyRequests: Map<String, List<BuyRequest>> = emptyMap(),
    readThrough: Map<String, Long> = emptyMap(),
    error: String?,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val ordered = conversationsByRecentMessage(conversations, messages, buyRequests)
    val listState = rememberLazyListState()
    val openThread = rememberUpdatedState(onOpen)
    var pivotId by remember { mutableStateOf<String?>(null) }
    val band = rememberInboxRubberBand()

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    modifier = Modifier.size(20.dp),
                )
            }
            Text("Marketplace chats", style = MaterialTheme.typography.titleMedium)
        }
        if (error != null) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (conversations.isEmpty()) {
            Text(
                "No conversations yet.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Box(Modifier.weight(1f).clipToBounds()) {
            LazyColumn(
                state = listState,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(band)
                        .offset { IntOffset(0, band.stretch.roundToInt()) }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val id = hitConversation(listState, down.position.y) ?: return@awaitEachGesture
                                pivotId = id
                                val origin = down.position
                                var dragged = false
                                val slop = viewConfiguration.touchSlop
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if ((change.position - origin).getDistance() > slop) dragged = true
                                        if (!change.pressed) break
                                    }
                                } finally {
                                    if (pivotId == id) pivotId = null
                                }
                                if (!dragged) openThread.value(id)
                            }
                        },
                overscrollEffect = null,
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
            ) {
                items(ordered, key = { it.id }) { conversation ->
                    val header = chatHeader(conversation, viewerId, users, listings, requests)
                    val preview =
                        chatPreview(
                            conversation,
                            messages[conversation.id].orEmpty(),
                            buyRequests[conversation.id].orEmpty(),
                        )
                    val unseen = isUnseen(preview.text != null, preview.at, readThrough[conversation.id])
                    ChatInboxRow(
                        name = header.otherStudentName,
                        itemTitle = header.itemTitle,
                        photoUrl = chatListingPhotoUrl(conversation, listings),
                        preview = preview.text,
                        timeLabel = preview.text?.let { formatTimeAgo(preview.at, now) },
                        unseen = unseen,
                        highlighted = pivotId == conversation.id,
                        onOpen = { onOpen(conversation.id) },
                    )
                }
            }
        }
    }
}

@Composable
fun ChatThreadScreen(
    conversation: Conversation?,
    messages: List<Message>,
    listings: List<Listing>,
    requests: List<Request>,
    users: List<User>,
    viewerId: String,
    buyRequests: List<BuyRequest> = emptyList(),
    error: String?,
    onSend: (String, String?) -> Unit,
    onSendBuyRequest: (Long, MeetupZone) -> Unit = { _, _ -> },
    onAcceptBuyRequest: (String) -> Unit = {},
    onRejectBuyRequest: (String) -> Unit = {},
    onBack: () -> Unit,
    onViewMoreItems: () -> Unit = {},
    peerReadAt: Long? = null,
    modifier: Modifier = Modifier,
) {
    val navigator = LocalNavigator.current
    val listingState = LocalListings.current
    val requestState = LocalRequests.current
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val listState = rememberLazyListState()
    var draft by remember(conversation?.id) { mutableStateOf("") }
    var photoCaption by remember(conversation?.id) { mutableStateOf("") }
    var cameraNote by remember(conversation?.id) { mutableStateOf<String?>(null) }
    var composingOffer by remember(conversation?.id) { mutableStateOf(false) }
    var attachMenu by remember(conversation?.id) { mutableStateOf(false) }
    val photos =
        rememberPhotoUploader(PhotoFolder.CHAT) { url ->
            onSend(photoCaption, url)
            if (draft.trim() == photoCaption) draft = ""
        }
    val pickPhotos =
        rememberPhotoPicker(maxItems = 1) { picked ->
            if (photos.uploading) return@rememberPhotoPicker
            val photo = picked.firstOrNull() ?: return@rememberPhotoPicker
            photoCaption = draft.trim()
            cameraNote = null
            attachMenu = false
            photos.pending.filter { it.error != null }.forEach { photos.dismiss(it.id) }
            photos.add(photo)
        }
    val openCamera =
        rememberCameraCapture(
            onCaptured = { photo ->
                if (photos.uploading) return@rememberCameraCapture
                photoCaption = draft.trim()
                cameraNote = null
                attachMenu = false
                photos.pending.filter { it.error != null }.forEach { photos.dismiss(it.id) }
                photos.add(photo)
            },
            onUnavailable = { message ->
                attachMenu = false
                cameraNote = message
            },
        )
    var showItem by remember { mutableStateOf(false) }
    val listing = conversation?.listingId?.let { id -> listings.firstOrNull { it.id == id } }
    val soldListing = listing?.takeIf { shouldShowSoldListingNotice(it) }
    val requestItem = conversation?.requestId?.let { id -> requests.firstOrNull { it.id == id } }
    val linked = listing != null || requestItem != null
    val isBuyer = conversation?.buyerId == viewerId
    val isSeller = conversation?.sellerId == viewerId
    val isParticipant = isBuyer || isSeller
    val timeline =
        (messages.map { ThreadEntry.Text(it) } + buyRequests.map { ThreadEntry.Offer(it) })
            .sortedBy { it.createdAt }
    val scope = rememberCoroutineScope()
    var followLatest by remember { mutableStateOf(true) }
    var scrollForSend by remember { mutableStateOf(false) }
    var autoScrolling by remember { mutableStateOf(false) }
    var launchedId by remember { mutableStateOf<String?>(null) }
    var knownIds by remember { mutableStateOf(emptySet<String>()) }
    var sawHistory by remember { mutableStateOf(false) }
    val rowCount = timeline.size
    val otherId = conversation?.let { if (it.buyerId == viewerId) it.sellerId else it.buyerId }
    val otherUser =
        otherId?.let { id ->
            users.firstOrNull { it.id == id }
                ?: User(id = id, firstName = " ", lastName = " ", email = "", createdAt = 0L)
        }
    val receiptId =
        if (peerReadAt == null) {
            null
        } else {
            messages
                .filter { it.senderId == viewerId && it.createdAt <= peerReadAt }
                .maxByOrNull { it.createdAt }
                ?.id
        }

    LaunchedEffect(messages) {
        val ids = messages.map { it.id }.toSet()
        val fresh = messages.filter { it.senderId == viewerId && it.id !in knownIds }
        if (sawHistory && fresh.isNotEmpty()) {
            launchedId = fresh.maxBy { it.createdAt }.id
            scrollForSend = true
        }
        knownIds = ids
        sawHistory = true
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling || autoScrolling) return@collect
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@collect
            followLatest = last >= info.totalItemsCount - 1
        }
    }
    LaunchedEffect(timeline.lastOrNull()?.key) {
        if (rowCount == 0) return@LaunchedEffect
        if (followLatest || scrollForSend) {
            autoScrolling = true
            listState.animateScrollToItem(rowCount - 1)
            followLatest = true
            scrollForSend = false
            autoScrolling = false
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().fitInside(WindowInsetsRulers.Ime.current)) {
        val offerPanelHeight = maxHeight / 2
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                if (conversation == null) {
                    Text("Conversation", style = MaterialTheme.typography.titleMedium)
                } else {
                    val header = chatHeader(conversation, viewerId, users, listings, requests)
                    Column(Modifier.weight(1f)) {
                        Text(
                            header.itemTitle,
                            modifier = if (linked) Modifier.clickable { showItem = true } else Modifier,
                            color = if (linked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${header.itemKind} · ${header.otherStudentName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider()
            if (soldListing != null) {
                SoldListingNotice(soldListing, onViewMoreItems)
                HorizontalDivider()
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(timeline, key = { it.key }) { entry ->
                        when (entry) {
                            is ThreadEntry.Text ->
                                MessageBubble(
                                    message = entry.message,
                                    mine = entry.message.senderId == viewerId,
                                    senderName = studentName(entry.message.senderId, users),
                                    timeLabel = formatTimeAgo(entry.message.createdAt, now),
                                    sendOff = entry.message.id == launchedId,
                                    onSendOffFinished = { if (launchedId == entry.message.id) launchedId = null },
                                    receipt = if (entry.message.id == receiptId) otherUser else null,
                                )
                            is ThreadEntry.Offer ->
                                BuyRequestCard(
                                    buyRequest = entry.buyRequest,
                                    fromBuyer = entry.buyRequest.buyerId == viewerId,
                                    canDecide =
                                        entry.buyRequest.status == OfferStatus.PENDING &&
                                            entry.buyRequest.buyerId != viewerId,
                                    timeLabel = formatTimeAgo(entry.buyRequest.createdAt, now),
                                    onAccept = { onAcceptBuyRequest(entry.buyRequest.id) },
                                    onReject = { onRejectBuyRequest(entry.buyRequest.id) },
                                )
                        }
                    }
                }
                if (!followLatest && rowCount > 0) {
                    Surface(
                        onClick = {
                            scope.launch {
                                autoScrolling = true
                                listState.animateScrollToItem(rowCount - 1)
                                followLatest = true
                                autoScrolling = false
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).size(40.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                SendArrow,
                                contentDescription = "Latest messages",
                                modifier = Modifier.graphicsLayer { rotationZ = 180f },
                            )
                        }
                    }
                }
            }
            val photoProblem = photos.pending.firstOrNull { it.error != null }?.error
            val notice = photoProblem ?: cameraNote ?: error
            if (photos.uploading) {
                Text(
                    "Sending photo…",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (notice != null) {
                Text(
                    notice,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (composingOffer && isParticipant) {
                BuyRequestComposer(
                    onSend = { cents, zone ->
                        onSendBuyRequest(cents, zone)
                        composingOffer = false
                    },
                    onCancel = { composingOffer = false },
                    modifier = Modifier.fillMaxWidth().height(offerPanelHeight),
                )
            }
            if (attachMenu && isParticipant) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachChoice(CameraIcon, "Camera", onClick = { openCamera() })
                    AttachChoice(PhotosIcon, "Photos", onClick = { pickPhotos() })
                    AttachChoice(Icons.Filled.ShoppingCart, "Buy Request", onClick = {
                        attachMenu = false
                        composingOffer = true
                    })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isParticipant) {
                        IconButton(
                            onClick = {
                                if (attachMenu) {
                                    attachMenu = false
                                } else {
                                    composingOffer = false
                                    attachMenu = true
                                }
                            },
                        ) {
                            Icon(
                                if (attachMenu) Icons.Filled.Close else Icons.Filled.Add,
                                contentDescription = if (attachMenu) "Close" else "Add",
                            )
                        }
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier =
                            Modifier.weight(1f).padding(
                                start = if (isParticipant) 0.dp else 16.dp,
                                end = 16.dp,
                            ),
                        textStyle =
                            MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions =
                            KeyboardActions(
                                onSend = {
                                    submit(draft, conversation, viewerId, onSend) {
                                        draft = ""
                                        cameraNote = null
                                    }
                                },
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (draft.isEmpty()) {
                                    Text(
                                        "Message",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
                Surface(
                    onClick = {
                        submit(draft, conversation, viewerId, onSend) {
                            draft = ""
                            cameraNote = null
                        }
                    },
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(SendArrow, contentDescription = "Send")
                    }
                }
            }
        }
    }
    if (showItem && listing != null) {
        ListingDetailsDialog(
            listing = listing,
            seller = listingState.seller(listing),
            isOwner = listingState.isOwner(listing),
            onDismiss = { showItem = false },
            onMarkSold = {
                listingState.markSold(listing.id)
                showItem = false
            },
            onDelete = {
                listingState.deleteListing(listing.id)
                showItem = false
            },
            canMessage = false,
        )
    }
    if (showItem && requestItem != null) {
        RequestDetailsDialog(
            request = requestItem,
            now = now,
            onDismiss = { showItem = false },
            isOwner = requestItem.ownerId == viewerId,
            onEdit = {
                showItem = false
                navigator.navigate(EditRequestScreenKey(requestItem.id))
            },
            onClose = {
                requestState.close(requestItem.id)
                showItem = false
            },
            onMarkFulfilled = {
                requestState.markFulfilled(requestItem.id)
                showItem = false
            },
            onDelete = {
                requestState.delete(requestItem.id)
                showItem = false
            },
            canMessage = false,
        )
    }
}

@Composable
private fun ChatInboxRow(
    name: String,
    itemTitle: String,
    photoUrl: String?,
    preview: String?,
    timeLabel: String?,
    unseen: Boolean,
    highlighted: Boolean,
    onOpen: () -> Unit,
) {
    val nameStyle = MaterialTheme.typography.titleMedium
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (highlighted) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .semantics {
                    role = Role.Button
                    onClick {
                        onOpen()
                        true
                    }
                },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatListingThumb(photoUrl, itemTitle)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    modifier = Modifier.weight(1f),
                    style = nameStyle,
                    fontWeight = if (unseen) FontWeight.Bold else nameStyle.fontWeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (timeLabel != null) {
                    Text(
                        timeLabel,
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                itemTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (preview != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        preview,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (unseen) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (unseen) {
                        Box(
                            Modifier
                                .padding(start = 8.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .semantics { contentDescription = "Unseen" },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatListingThumb(
    url: String?,
    description: String,
) {
    Box(
        Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank()) {
            ChatPhotoPlaceholder()
        } else {
            KamelImage(
                resource = { asyncPainterResource(data = url) },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onLoading = { CircularProgressIndicator(Modifier.size(20.dp)) },
                onFailure = { ChatPhotoPlaceholder() },
            )
        }
    }
}

@Composable
private fun ChatPhotoPlaceholder() {
    Icon(
        Icons.Filled.ShoppingCart,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun hitConversation(
    state: LazyListState,
    y: Float,
): String? {
    val item =
        state.layoutInfo.visibleItemsInfo.firstOrNull { info ->
            y >= info.offset && y < info.offset + info.size
        } ?: return null
    return item.key as? String
}

/** Web overscroll only clamps, so the inbox list stretches itself and springs back. */
@Composable
private fun rememberInboxRubberBand(): InboxRubberBand {
    val maxPx = with(LocalDensity.current) { 96.dp.toPx() }
    val band = remember { InboxRubberBand(maxPx) }
    band.maxPx = maxPx
    return band
}

private class InboxRubberBand(
    var maxPx: Float,
) : NestedScrollConnection {
    var stretch by mutableFloatStateOf(0f)
        private set

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        return Offset(0f, consumeReturn(available.y))
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        stretch = damp(stretch, available.y, maxPx)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val from = stretch
        if (from == 0f) return Velocity.Zero
        animate(
            initialValue = from,
            targetValue = 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        ) { value, _ ->
            stretch = value
        }
        return available
    }

    private fun consumeReturn(delta: Float): Float {
        val current = stretch
        if (current == 0f || delta == 0f) return 0f
        if (current > 0f && delta < 0f) {
            val next = (current + delta).coerceAtLeast(0f)
            stretch = next
            return next - current
        }
        if (current < 0f && delta > 0f) {
            val next = (current + delta).coerceAtMost(0f)
            stretch = next
            return next - current
        }
        return 0f
    }
}

private fun damp(
    current: Float,
    delta: Float,
    max: Float,
): Float {
    if (delta == 0f || max <= 0f) return current
    val resistance = 1f + abs(current) / max
    return (current + delta / resistance).coerceIn(-max, max)
}

@Composable
private fun AttachChoice(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label)
        }
        Text(
            label,
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

private val SendArrow: ImageVector =
    ImageVector
        .Builder(
            name = "SendArrow",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3f)
                lineTo(5f, 11f)
                lineTo(8.5f, 11f)
                lineTo(8.5f, 21f)
                lineTo(15.5f, 21f)
                lineTo(15.5f, 11f)
                lineTo(19f, 11f)
                close()
            }
        }.build()

private val CameraIcon: ImageVector =
    ImageVector
        .Builder(
            name = "Camera",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(9f, 6f)
                lineTo(7.5f, 8.5f)
                lineTo(3f, 8.5f)
                lineTo(3f, 19f)
                lineTo(21f, 19f)
                lineTo(21f, 8.5f)
                lineTo(16.5f, 8.5f)
                lineTo(15f, 6f)
                close()
            }
        }.build()

private val PhotosIcon: ImageVector =
    ImageVector
        .Builder(
            name = "Photos",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 3f)
                lineTo(21f, 3f)
                lineTo(21f, 15f)
                lineTo(16f, 15f)
                lineTo(16f, 21f)
                lineTo(3f, 21f)
                lineTo(3f, 8f)
                lineTo(8f, 8f)
                close()
            }
        }.build()

@Composable
private fun MessageBubble(
    message: Message,
    mine: Boolean,
    senderName: String,
    timeLabel: String,
    sendOff: Boolean = false,
    onSendOffFinished: () -> Unit = {},
    receipt: User? = null,
) {
    val density = LocalDensity.current
    val scale = remember { Animatable(if (sendOff) 0.55f else 1f) }
    val rise = remember { Animatable(if (sendOff) with(density) { 36.dp.toPx() } else 0f) }
    LaunchedEffect(sendOff) {
        if (!sendOff) return@LaunchedEffect
        scale.snapTo(0.55f)
        rise.snapTo(with(density) { 36.dp.toPx() })
        launch {
            scale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            )
        }
        rise.animateTo(
            0f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        )
        onSendOffFinished()
    }
    Column(
        modifier =
            Modifier.fillMaxWidth().graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                translationY = rise.value
            },
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    ) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!mine) {
                    Text(senderName, style = MaterialTheme.typography.labelMedium)
                }
                val photo = message.imageUrl?.takeIf { it.isNotBlank() }
                if (photo != null) {
                    KamelImage(
                        resource = { asyncPainterResource(data = photo) },
                        contentDescription = "Photo",
                        modifier =
                            Modifier
                                .size(width = 220.dp, height = 160.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                        onLoading = { CircularProgressIndicator(Modifier.size(20.dp)) },
                        onFailure = { ChatPhotoPlaceholder() },
                    )
                }
                if (message.body.isNotBlank()) {
                    Text(message.body, style = MaterialTheme.typography.bodyMedium)
                }
                Text(timeLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
        if (receipt != null) {
            Avatar(receipt, modifier = Modifier.padding(top = 4.dp), size = 20.dp)
        }
    }
}

@Composable
private fun SoldListingNotice(
    listing: Listing,
    onViewMoreItems: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 480.dp) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoldListingNoticeSummary(listing)
                    JACpotButton(
                        text = "View more items",
                        onClick = onViewMoreItems,
                        modifier = Modifier.fillMaxWidth(),
                        style = ButtonStyle.Outlined,
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SoldListingNoticeSummary(listing, Modifier.weight(1f))
                    JACpotButton(
                        text = "View more items",
                        onClick = onViewMoreItems,
                        style = ButtonStyle.Outlined,
                    )
                }
            }
        }
    }
}

@Composable
private fun SoldListingNoticeSummary(
    listing: Listing,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatListingThumb(listing.photoUrls.firstOrNull(), listing.title)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Marketplace listing", style = MaterialTheme.typography.titleSmall)
            Text(
                "No longer available",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

internal fun shouldShowSoldListingNotice(listing: Listing?): Boolean = listing?.status == ListingStatus.SOLD

private sealed interface ThreadEntry {
    val key: String
    val createdAt: Long

    data class Text(
        val message: Message,
    ) : ThreadEntry {
        override val key: String = "m-${message.id}"
        override val createdAt: Long = message.createdAt
    }

    data class Offer(
        val buyRequest: BuyRequest,
    ) : ThreadEntry {
        override val key: String = "o-${buyRequest.id}"
        override val createdAt: Long = buyRequest.createdAt
    }
}

private fun submit(
    draft: String,
    conversation: Conversation?,
    viewerId: String,
    onSend: (String, String?) -> Unit,
    clearDraft: () -> Unit,
) {
    if (conversation == null) return
    val candidate =
        Message(
            id = "draft",
            conversationId = conversation.id,
            senderId = viewerId,
            body = draft,
            createdAt = 0L,
        )
    if (validateMessage(candidate) != null) return
    onSend(draft, null)
    clearDraft()
}
