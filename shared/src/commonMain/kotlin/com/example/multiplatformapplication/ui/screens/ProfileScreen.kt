package com.example.multiplatformapplication.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.model.ChangePasswordRequest
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.model.validatePhotoUrl
import com.example.multiplatformapplication.navigation.LocalAuth
import com.example.multiplatformapplication.ui.components.Avatar
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.ChangePasswordDialog
import com.example.multiplatformapplication.ui.components.JACpotButton
import com.example.multiplatformapplication.ui.components.JACpotTextField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.multiplatformapplication.model.MAX_PHOTO_BYTES
import com.example.multiplatformapplication.model.PhotoFolder
import com.example.multiplatformapplication.ui.components.rememberPhotoPicker

internal data class NameErrors(
    val firstName: String? = null,
    val lastName: String? = null,
) {
    val any get() = firstName != null || lastName != null
}

internal fun validateName(
    firstName: String,
    lastName: String,
) = NameErrors(
    firstName = if (firstName.isBlank()) "First name is required." else null,
    lastName = if (lastName.isBlank()) "Last name is required." else null,
)

@Composable
fun ProfileScreen(
    user: User,
    onSaveName: suspend (firstName: String, lastName: String) -> Unit,
    onSavePhoto: suspend (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val auth = LocalAuth.current
    val scope = rememberCoroutineScope()
    var changingPhoto by remember { mutableStateOf(false) }
    var changingPassword by remember { mutableStateOf(false) }
    var firstName by remember(user.firstName) { mutableStateOf(user.firstName) }
    var lastName by remember(user.lastName) { mutableStateOf(user.lastName) }
    var submitted by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    val errors = if (submitted) validateName(firstName, lastName) else NameErrors()

    fun save() {
        submitted = true
        if (validateName(firstName, lastName).any || busy) return
        busy = true
        serverError = null
        scope.launch {
            try {
                onSaveName(firstName.trim(), lastName.trim())
                saved = true
                delay(2000)
                saved = false
            } catch (error: ApiException) {
                serverError = error.message
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                serverError = "Could not reach JACpot. Try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Your profile", style = MaterialTheme.typography.headlineMedium)
        HorizontalDivider()
        BoxWithConstraints {
            val wide = maxWidth >= 560.dp
            val photo: @Composable () -> Unit = {
                Box(Modifier.size(PHOTO_SIZE)) {
                    Avatar(user, size = PHOTO_SIZE)
                    OutlinedButton(
                        onClick = { changingPhoto = true },
                        modifier = Modifier.align(Alignment.BottomStart),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) { Text("Edit") }
                }
            }
            val form: @Composable (Modifier) -> Unit = { formModifier ->
                Column(formModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    JACpotTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "First name",
                        errorText = errors.firstName,
                        singleLine = true,
                    )
                    JACpotTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "Last name",
                        errorText = errors.lastName,
                        singleLine = true,
                    )
                    Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    serverError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                        OutlinedButton(
                            onClick = { changingPassword = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        ) { Text("Change password") }
                        Button(
                            onClick = ::save,
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = UpdateGreen, contentColor = Color.White),
                        ) {
                            AnimatedContent(saved) { done ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (done) Icon(Icons.Default.Check, contentDescription = null)
                                    Text(if (done) "Update successful" else "Update profile")
                                }
                            }
                        }
                    }
                }
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    form(Modifier.weight(1f))
                    photo()
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    photo()
                    form(Modifier.fillMaxWidth())
                }
            }
        }
        MyPosts(user.id, Modifier.padding(top = 12.dp))
    }

    if (changingPhoto) {
        EditPhotoDialog(user = user, onDismiss = { changingPhoto = false }, onSave = onSavePhoto)
    }
    if (changingPassword) {
        ChangePasswordDialog(
            onDismiss = { changingPassword = false },
            onSubmit = { current, new -> auth.api.changePassword(ChangePasswordRequest(current, new)) },
        )
    }
}

private val PHOTO_SIZE = 200.dp
private val UpdateGreen = Color(0xFF2DA44E)

@Composable
private fun EditPhotoDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: suspend (url: String) -> Unit,
) {
    val auth = LocalAuth.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(user.profilePhotoUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // One save at a time; any failure shows under the link field and keeps the dialog open.
    fun launchSave(work: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                work()
                onDismiss()
            } catch (e: ApiException) {
                error = e.message
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                error = "Could not reach JACpot. Try again."
            } finally {
                busy = false
            }
        }
    }

    fun submit() {
        error = validatePhotoUrl(url.trim())
        if (error != null || busy) return
        launchSave { onSave(url.trim()) }
    }

    // Uploading saves right away, so the new photo replaces the old one without a second Save press.
    // shortcut: the previous profile photo stays in Supabase Storage until a cleanup job exists.
    val pickPhoto =
        rememberPhotoPicker(maxItems = 1) { picked ->
            val photo = picked.firstOrNull()
            if (photo != null && !busy) {
                error = null
                launchSave {
                    val bytes = photo.read()
                    if (bytes.size > MAX_PHOTO_BYTES) throw ApiException("Photos must be 10 MB or smaller.")
                    onSave(auth.api.uploadPhoto(bytes, photo.name, PhotoFolder.PROFILES))
                }
            }
        }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Change photo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                JACpotButton(
                    if (busy) "Saving..." else "Upload from device",
                    onClick = pickPhoto,
                    modifier = Modifier.fillMaxWidth(),
                    style = ButtonStyle.Outlined,
                    enabled = !busy,
                )
                Text(
                    "Or paste an image link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                JACpotTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "Image link (leave empty to remove)",
                    errorText = error,
                    singleLine = true,
                )
            }
        },
        confirmButton = { JACpotButton("Save", onClick = ::submit, enabled = !busy) },
        dismissButton = { JACpotButton("Cancel", onClick = onDismiss, style = ButtonStyle.Text, enabled = !busy) },
    )
}
