package com.example.multiplatformapplication.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.state.LocalListings
import com.example.multiplatformapplication.state.LocalRequests
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.JACpotButton

/** Shown when a launcher opened JACpot and wants a result: previews the text and sends it back. */
@Composable
internal fun LauncherBanner() {
    val link = LaunchLinks.active?.takeIf { it.wantsResult && it.target != LaunchTarget.NEW_REQUEST } ?: return
    val student = LocalAuth.current.session?.user ?: return
    val result = launchResult(link, student, LocalListings.current.activeListings, LocalRequests.current.requests)
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Opened from another JAC app", style = MaterialTheme.typography.titleSmall)
            Text(result, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JACpotButton("Send back", onClick = { LaunchLinks.send(result) })
                JACpotButton("Stay in JACpot", onClick = LaunchLinks::dismiss, style = ButtonStyle.Text)
            }
        }
    }
}
