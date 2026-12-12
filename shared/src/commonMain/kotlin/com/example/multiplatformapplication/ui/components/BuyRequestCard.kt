package com.example.multiplatformapplication.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.BuyRequest
import com.example.multiplatformapplication.model.OfferStatus
import com.example.multiplatformapplication.model.formatPrice
import com.example.multiplatformapplication.model.label

/** A sent offer. Status and the seller's buttons exist only on this card. */
@Composable
fun BuyRequestCard(
    buyRequest: BuyRequest,
    fromBuyer: Boolean,
    canDecide: Boolean,
    timeLabel: String,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.fillMaxWidth(),
        contentAlignment = if (fromBuyer) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Buy Request", style = MaterialTheme.typography.titleMedium)
                Text("${formatPrice(buyRequest.priceCents)} CAD", style = MaterialTheme.typography.titleLarge)
                Text(buyRequest.meetupZone.label, style = MaterialTheme.typography.bodyMedium)
                CampusMap(selected = buyRequest.meetupZone)
                OfferStatusChip(buyRequest.status)
                if (canDecide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JACpotButton("Accept", onClick = onAccept, modifier = Modifier.weight(1f))
                        JACpotButton(
                            "Reject",
                            onClick = onReject,
                            modifier = Modifier.weight(1f),
                            style = ButtonStyle.Outlined,
                        )
                    }
                }
                Text(
                    timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OfferStatusChip(status: OfferStatus) {
    val (background, foreground) =
        when (status) {
            OfferStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            OfferStatus.ACCEPTED -> Color(0xFFD8F3DC) to Color(0xFF146C2E)
            OfferStatus.DECLINED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        }
    Surface(color = background, contentColor = foreground, shape = MaterialTheme.shapes.small) {
        Text(
            status.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
