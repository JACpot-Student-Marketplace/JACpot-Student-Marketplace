package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.NewRequest
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.navigation.LocalNavigator
import com.example.multiplatformapplication.state.RequestDraft
import com.example.multiplatformapplication.state.draftFromText
import com.example.multiplatformapplication.state.matchListings
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.HighlightTag
import com.example.multiplatformapplication.ui.components.JACpotButton
import com.example.multiplatformapplication.ui.components.JACpotDropdown
import com.example.multiplatformapplication.ui.components.JACpotTextField
import com.example.multiplatformapplication.ui.components.ListingCard
import kotlin.time.Clock

private val monthNames =
    listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

// First entry of the optional date dropdowns: picking it clears the choice.
private const val NONE = "—"

private const val STAGE_ASK = "ask"
private const val STAGE_MATCH = "match"
private const val STAGE_DRAFT = "draft"

/**
 * New requests start as a chat: the student says what they need, we look for listings that loosely fit
 * ("Is this what you're looking for?"), and only if none is right do they get a request form pre-filled
 * from their sentence. Editing skips the chat. One message per round; Back returns to the earlier step.
 */
@Composable
fun CreateRequestScreen(
    onSubmit: (NewRequest) -> Unit,
    error: String? = null,
    /** Set to edit an existing request: the form starts filled with its values. */
    editing: Request? = null,
    /** What the marketplace has right now (all of it, not paged). */
    listings: List<Listing> = emptyList(),
    listingsError: String? = null,
    currentUserId: String? = null,
) {
    val navigator = LocalNavigator.current
    if (editing != null) {
        RequestFormScreen(onSubmit, error, editing, onBack = { navigator.pop() })
        return
    }
    // Only strings are saved: matches are recomputed from the message so a rotation never needs Listing objects.
    var stage by rememberSaveable { mutableStateOf(STAGE_ASK) }
    var input by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var openListingId by rememberSaveable { mutableStateOf<String?>(null) }
    val matches = remember(message, listings, currentUserId) { matchListings(message, listings, currentUserId) }

    when (stage) {
        STAGE_DRAFT ->
            RequestFormScreen(
                onSubmit = onSubmit,
                error = error,
                draft = draftFromText(message),
                note =
                    when {
                        message.isBlank() -> null
                        listings.isEmpty() || listingsError != null -> "Couldn't check listings, so here's a draft. Please check it."
                        else -> "Nothing matched, so here's a draft from what you wrote. Please check it."
                    },
                onBack = { stage = if (matches.isEmpty()) STAGE_ASK else STAGE_MATCH },
            )
        STAGE_MATCH -> {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JACpotButton("Back", onClick = { stage = STAGE_ASK }, style = ButtonStyle.Outlined)
                HighlightTag("Smart assist")
                Bubble(message, fromUser = true)
                Bubble("Is this what you're looking for? Tap a listing to open it.", fromUser = false)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    matches.forEach {
                        ListingCard(
                            it,
                            onClick = { openListingId = it.id },
                            photoAspectRatio = 4f / 3f,
                            modifier = Modifier.width(200.dp),
                        )
                    }
                }
                JACpotButton("None of these, draft my request", onClick = { stage = STAGE_DRAFT }, modifier = Modifier.fillMaxWidth())
            }
            ListingDetailsHost(openListingId, onClose = { openListingId = null })
        }
        else ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .fitInside(
                            WindowInsetsRulers.Ime.current,
                        ).verticalScroll(rememberScrollState())
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JACpotButton("Back", onClick = { navigator.pop() }, style = ButtonStyle.Outlined)
                HighlightTag("Smart assist")
                Text("Post a request", style = MaterialTheme.typography.headlineMedium)
                Bubble("What do you need? For example: \"english book for course 2a under 20 dollars\".", fromUser = false)
                JACpotTextField(input, { input = it }, Modifier.fillMaxWidth(), label = "Describe what you're looking for", maxLines = 4)
                JACpotButton(
                    "Send",
                    onClick = {
                        message = input.trim()
                        // Straight to the draft when nothing matches, so the student never sees an empty "is this it?".
                        stage = if (matchListings(message, listings, currentUserId).isEmpty()) STAGE_DRAFT else STAGE_MATCH
                    },
                    enabled = input.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                )
                JACpotButton("Skip, fill in the form", onClick = {
                    message = ""
                    stage = STAGE_DRAFT
                }, style = ButtonStyle.Text)
            }
    }
}

@Composable
private fun Bubble(
    text: String,
    fromUser: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (fromUser) colors.primaryContainer else colors.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(if (fromUser) 0.85f else 1f),
    ) {
        Text(text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RequestFormScreen(
    onSubmit: (NewRequest) -> Unit,
    error: String?,
    editing: Request? = null,
    draft: RequestDraft = RequestDraft(),
    note: String? = null,
    onBack: () -> Unit,
) {
    val neededBy = editing?.neededBy?.let { civilDate(it) }
    var title by rememberSaveable { mutableStateOf(editing?.title ?: draft.title) }
    var description by rememberSaveable { mutableStateOf(editing?.description ?: draft.description) }
    var courseCode by rememberSaveable { mutableStateOf(editing?.courseCode ?: draft.courseCode) }
    var budget by rememberSaveable { mutableStateOf(editing?.maxBudgetCents?.let { formatBudgetInput(it) } ?: draft.budgetText) }
    var month by rememberSaveable { mutableStateOf(neededBy?.second) }
    var day by rememberSaveable { mutableStateOf(neededBy?.third) }
    var year by rememberSaveable { mutableStateOf(neededBy?.first) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    // Re-checked on every change once Post was pressed, so errors vanish as soon as the input is fixed.
    fun check() = validateRequestForm(title, description, courseCode, budget, month, day, year, Clock.System.now().toEpochMilliseconds())
    val errors = if (submitted) check() else RequestFormErrors()

    val thisYear = currentYear()
    val pickedMonth = month
    val dayCount = if (pickedMonth == null) 31 else daysInMonth(pickedMonth, year)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .fitInside(WindowInsetsRulers.Ime.current)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        JACpotButton("Back", onClick = onBack, style = ButtonStyle.Outlined)
        Text(if (editing == null) "Post a request" else "Edit request", style = MaterialTheme.typography.headlineMedium)
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Text(
            "Tell students what you need. Add a course code, a maximum budget, or both.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        JACpotTextField(title, { title = it }, Modifier.fillMaxWidth(), label = "Item title", maxLines = 2, errorText = errors.title)
        JACpotTextField(description, {
            description = it
        }, Modifier.fillMaxWidth(), label = "Description", maxLines = 4, errorText = errors.description)
        JACpotTextField(courseCode, {
            courseCode = it
        }, Modifier.fillMaxWidth(), label = "Course code", singleLine = true, errorText = errors.courseOrBudget)
        JACpotTextField(
            budget,
            { budget = it },
            Modifier.fillMaxWidth(),
            label = "Maximum budget (CAD)",
            errorText = errors.budget ?: errors.courseOrBudget,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )

        Text("Needed by (optional)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JACpotDropdown(
                label = "Month",
                options = listOf(NONE) + monthNames,
                selected = month?.let { monthNames[it - 1] } ?: "",
                onSelect = { picked ->
                    month = monthNames.indexOf(picked).takeIf { it >= 0 }?.plus(1)
                    // A shorter month can make the chosen day invalid (e.g. 31 -> February).
                    day = day?.takeIf { month == null || it <= daysInMonth(month!!, year) }
                },
                modifier = Modifier.weight(1.4f),
            )
            JACpotDropdown(
                label = "Day",
                options = listOf(NONE) + (1..dayCount).map { it.toString() },
                selected = day?.toString() ?: "",
                onSelect = { day = it.toIntOrNull() },
                modifier = Modifier.weight(1f),
            )
            JACpotDropdown(
                label = "Year",
                options = listOf(NONE, thisYear.toString(), (thisYear + 1).toString()),
                selected = year?.toString() ?: "",
                onSelect = { picked ->
                    year = picked.toIntOrNull()
                    day = day?.takeIf { month == null || it <= daysInMonth(month!!, year) }
                },
                modifier = Modifier.weight(1f),
            )
        }
        errors.neededBy?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

        JACpotButton(
            if (editing == null) "Post request" else "Save changes",
            onClick = {
                submitted = true
                if (!check().any) onSubmit(buildRequest(title, description, courseCode, budget, month, day, year))
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
