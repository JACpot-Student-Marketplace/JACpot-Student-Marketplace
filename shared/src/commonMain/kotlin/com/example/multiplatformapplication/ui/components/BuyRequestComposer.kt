package com.example.multiplatformapplication.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.MAX_OFFER_CENTS
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.adjustOfferCents
import com.example.multiplatformapplication.model.label
import com.example.multiplatformapplication.model.offerPriceField
import com.example.multiplatformapplication.model.offerPriceInput
import com.example.multiplatformapplication.model.parseOfferDollars

/** Draft offer above the message row. Status is omitted until this is sent. */
@Composable
fun BuyRequestComposer(
    onSend: (priceCents: Long, meetupZone: MeetupZone) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val priceState = rememberTextFieldState("0")
    val priceText = priceState.text.toString()
    var zoneName by rememberSaveable { mutableStateOf<String?>(null) }
    val zone = zoneName?.let { name -> MeetupZone.entries.find { it.name == name } }
    val cents = parseOfferDollars(priceText)
    val priceError =
        when {
            priceText.isEmpty() || priceText.endsWith(".") -> null
            cents == null -> "Price must be $10,000 or less."
            else -> null
        }
    val canStep = priceError == null
    val fill = MaterialTheme.colorScheme.surface
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Column(
            modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Buy Request",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = {
                        priceState.edit {
                            replace(0, length, offerPriceField(adjustOfferCents(cents ?: 0L, -100)))
                        }
                    },
                    enabled = canStep && (cents ?: 0L) > 0L,
                    modifier = Modifier.size(32.dp).semantics { contentDescription = "Decrease price" },
                ) {
                    Text("−", style = MaterialTheme.typography.titleMedium)
                }
                Text("$", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    state = priceState,
                    modifier = Modifier.weight(1f).height(40.dp),
                    placeholder = { Text("0", style = MaterialTheme.typography.bodySmall) },
                    textStyle = MaterialTheme.typography.bodySmall,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = priceError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    inputTransformation =
                        InputTransformation.byValue { current, proposed ->
                            offerPriceInput(proposed.toString()) ?: current
                        },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = fill,
                            unfocusedContainerColor = fill,
                            errorContainerColor = fill,
                        ),
                )
                Text("CAD", style = MaterialTheme.typography.labelSmall)
                IconButton(
                    onClick = {
                        priceState.edit {
                            replace(0, length, offerPriceField(adjustOfferCents(cents ?: 0L, 100)))
                        }
                    },
                    enabled = canStep && (cents ?: 0L) < MAX_OFFER_CENTS,
                    modifier = Modifier.size(32.dp).semantics { contentDescription = "Increase price" },
                ) {
                    Text("+", style = MaterialTheme.typography.titleMedium)
                }
            }
            if (priceError != null) {
                Text(priceError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            CampusMap(
                selected = zone,
                onSelect = { zoneName = it.name },
                compact = true,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    zone?.label ?: "Tap a green spot",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (zone == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val price = cents ?: return@Button
                        val place = zone ?: return@Button
                        onSend(price, place)
                    },
                    enabled = cents != null && zone != null,
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                ) {
                    Text("Send", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
