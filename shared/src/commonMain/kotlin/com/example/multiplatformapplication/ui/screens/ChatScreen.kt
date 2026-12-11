package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.data.chatHeader
import com.example.multiplatformapplication.data.conversationsByRecentMessage
import com.example.multiplatformapplication.data.studentName
import com.example.multiplatformapplication.model.Conversation
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.Message
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.formatTimeAgo
import com.example.multiplatformapplication.model.validateMessage
import com.example.multiplatformapplication.navigation.EditRequestScreenKey
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.ui.components.JACpotButton
import com.example.multiplatformapplication.ui.components.JACpotTextField
import com.example.multiplatformapplication.ui.components.ListingDetailsDialog
import com.example.multiplatformapplication.ui.components.RequestDetailsDialog
import kotlin.time.Clock

@Composable
fun ChatScreen(
    conversations: List<Conversation>,
    messages: Map<String, List<Message>>,
    listings: List<Listing>,
    requests: List<Request>,
    users: List<User>,
    viewerId: String,
    error: String?,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val ordered = conversationsByRecentMessage(conversations, messages)

    Column(modifier.fillMaxSize()) {
        Text(
            "Chat",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
        )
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
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(ordered, key = { it.id }) { conversation ->
                val header = chatHeader(conversation, viewerId, users, listings, requests)
                val loaded = messages[conversation.id].orEmpty().lastOrNull()
                val previewText = loaded?.body ?: conversation.lastMessageBody
                val previewAt = loaded?.createdAt ?: conversation.lastMessageAt
                Card(onClick = { onOpen(conversation.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(header.otherStudentName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${header.itemKind} · ${header.itemTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (previewText != null) {
                            Text(
                                previewText,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                formatTimeAgo(previewAt, now),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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
    error: String?,
    onSend: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigator = LocalNavigator.current
    val listingState = LocalListings.current
    val requestState = LocalRequests.current
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var showItem by remember { mutableStateOf(false) }
    val listing = conversation?.listingId?.let { id -> listings.firstOrNull { it.id == id } }
    val requestItem = conversation?.requestId?.let { id -> requests.firstOrNull { it.id == id } }
    val linked = listing != null || requestItem != null

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier.fillMaxSize().imePadding()) {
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
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    mine = message.senderId == viewerId,
                    senderName = studentName(message.senderId, users),
                    timeLabel = formatTimeAgo(message.createdAt, now),
                )
            }
        }
        HorizontalDivider()
        if (error != null) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JACpotTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = "Message",
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit(draft, conversation, viewerId, onSend) { draft = "" } }),
            )
            JACpotButton(
                "Send",
                onClick = { submit(draft, conversation, viewerId, onSend) { draft = "" } },
            )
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
private fun MessageBubble(
    message: Message,
    mine: Boolean,
    senderName: String,
    timeLabel: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!mine) {
                    Text(senderName, style = MaterialTheme.typography.labelMedium)
                }
                Text(message.body, style = MaterialTheme.typography.bodyMedium)
                Text(timeLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun submit(
    draft: String,
    conversation: Conversation?,
    viewerId: String,
    onSend: (String) -> Unit,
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
    onSend(draft)
    clearDraft()
}
