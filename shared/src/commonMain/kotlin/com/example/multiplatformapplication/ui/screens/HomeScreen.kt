package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.navigation.CreateRequestScreenKey
import com.example.multiplatformapplication.navigation.CreateScreenKey
import com.example.multiplatformapplication.navigation.LocalAuth
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.navigation.MarketplaceScreenKey
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.ui.components.AccountBadge
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.EmptyFeed
import com.example.multiplatformapplication.ui.components.HighlightTag
import com.example.multiplatformapplication.ui.components.JACpotButton
import com.example.multiplatformapplication.ui.components.ListingCard

private const val FRESH_COUNT = 6

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val listings = LocalListings.current
    val auth = LocalAuth.current
    // activeListings is already newest first.
    val fresh = listings.activeListings.take(FRESH_COUNT)
    var openListingId by rememberSaveable { mutableStateOf<String?>(null) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        LazyVerticalGrid(
            columns = if (wide) GridCells.Adaptive(240.dp) else GridCells.Fixed(1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(if (wide) 24.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeHeader(
                    firstName = auth.session?.user?.firstName,
                    onSearch = { navigator.navigate(MarketplaceScreenKey) },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                QuickActions(
                    onSell = { navigator.navigate(CreateScreenKey) },
                    onRequest = { navigator.navigate(CreateRequestScreenKey) },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                FreshHeader(onSeeAll = { navigator.navigate(MarketplaceScreenKey) })
            }
            if (fresh.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyFeed("Nothing new yet", "New listings from JAC students will show up here.")
                }
            }
            items(fresh, key = { it.id }) { listing ->
                ListingCard(
                    listing = listing,
                    onClick = { openListingId = listing.id },
                    photoAspectRatio = if (wide) 1f else 4f / 3f,
                )
            }
        }
    }

    ListingDetailsHost(openListingId, onClose = { openListingId = null })
}

@Composable
private fun HomeHeader(
    firstName: String?,
    onSearch: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("JACpot", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            HighlightTag("JAC")
            Spacer(Modifier.weight(1f))
            AccountBadge()
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Welcome back", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(firstName?.let { "Hi, $it!" } ?: "Welcome!", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Buy, sell and trade with other John Abbott students.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AiPromptBar(onClick = onSearch)
    }
}

// Not fully implemented yet I don't think tho
@Composable
private fun AiPromptBar(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "What are you looking for?",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HighlightTag("AI")
        }
    }
}

@Composable
private fun QuickActions(
    onSell: () -> Unit,
    onRequest: () -> Unit,
) {
    // Capped so the two buttons don't stretch across a desktop window.
    Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        JACpotButton("+ Sell an item", onClick = onSell, modifier = Modifier.weight(1f))
        JACpotButton("+ Request item", onClick = onRequest, modifier = Modifier.weight(1f), style = ButtonStyle.Outlined)
    }
}

@Composable
private fun FreshHeader(onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Just posted", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text("Fresh on Campus", style = MaterialTheme.typography.titleLarge)
        }
        JACpotButton("See all", onClick = onSeeAll, style = ButtonStyle.Text)
    }
}
