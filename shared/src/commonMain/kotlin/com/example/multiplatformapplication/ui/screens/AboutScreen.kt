package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.JACpotButton
import multiplatformapplication.shared.generated.resources.Res
import multiplatformapplication.shared.generated.resources.christopher
import multiplatformapplication.shared.generated.resources.jaden
import multiplatformapplication.shared.generated.resources.luca
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private data class Reason(
    val title: String,
    val body: String,
)

private data class Teammate(
    val name: String,
    val built: String,
    val portrait: DrawableResource,
)

private const val INTRO =
    "JACpot is a campus marketplace built by three third-year Computer Science students at John Abbott College. We wanted the second-hand buying and selling people already do day to day to exist inside our own student community."

private val reasons =
    listOf(
        Reason(
            "Textbooks",
            "We kept expensive textbooks after a course ended, and general listings often skip the details that matter here, such as which course a book is for and whether a used access code is still included. We wanted one place that connects students who have something with students who need it: an app we would use ourselves.",
        ),
        Reason(
            "Already on campus",
            "Abbott is where many of us already spend a lot of our time. When something we want shows up, both people are often already on campus. Agreeing on a time here replaces the hassle of meeting a stranger somewhere else.",
        ),
        Reason(
            "Spend less, reuse, meet here",
            "We hope students spend less, reuse items instead of buying new, and meet on campus instead of shipping them.",
        ),
    )

private val team =
    listOf(
        Teammate("Jaden Mayoff", "Listings", Res.drawable.jaden),
        Teammate("Luca Maiolo", "Requests", Res.drawable.luca),
        Teammate("Christopher Cardoza", "Accounts and chat", Res.drawable.christopher),
    )

@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            JACpotButton("Back", onClick = { navigator.pop() }, style = ButtonStyle.Outlined)
            Text("About us", style = MaterialTheme.typography.headlineMedium)
            Text(INTRO, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            reasons.forEach { ReasonCard(it) }
            Text("The team", style = MaterialTheme.typography.titleLarge)
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    team.forEach { TeammateCard(it, Modifier.weight(1f)) }
                }
            } else {
                team.forEach { TeammateCard(it, Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun ReasonCard(reason: Reason) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(reason.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(reason.body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TeammateCard(
    teammate: Teammate,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(teammate.portrait),
                contentDescription = teammate.name,
                modifier = Modifier.size(96.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            Text(teammate.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                "Third-year Computer Science",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(teammate.built, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}
