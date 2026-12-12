package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.launch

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
    var changingPhoto by remember { mutableStateOf(false) }
    val auth = LocalAuth.current
    var editingName by remember { mutableStateOf(false) }
    var changingPassword by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(user)
        Text("${user.firstName} ${user.lastName}", style = MaterialTheme.typography.headlineMedium)
        Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        JACpotButton("Change photo", onClick = { changingPhoto = true }, style = ButtonStyle.Outlined)
        JACpotButton("Edit name", onClick = { editingName = true }, style = ButtonStyle.Outlined)
        JACpotButton("Change password", onClick = { changingPassword = true }, style = ButtonStyle.Outlined)
        MyPosts(user.id, Modifier.padding(top = 12.dp))
    }

    if (editingName) {
        EditNameDialog(
            user = user,
            onDismiss = { editingName = false },
            onSave = onSaveName,
        )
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

@Composable
private fun EditNameDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: suspend (firstName: String, lastName: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var firstName by remember { mutableStateOf(user.firstName) }
    var lastName by remember { mutableStateOf(user.lastName) }
    var submitted by remember { mutableStateOf(false) }
    val errors = if (submitted) validateName(firstName, lastName) else NameErrors()

    fun submit() {
        submitted = true
        if (validateName(firstName, lastName).any || busy) return
        busy = true
        serverError = null
        scope.launch {
            try {
                onSave(firstName.trim(), lastName.trim())
                onDismiss()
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

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Edit name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                serverError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            JACpotButton("Save", onClick = ::submit)
        },
        dismissButton = { JACpotButton("Cancel", onClick = onDismiss, style = ButtonStyle.Text) },
    )
}

@Composable
private fun EditPhotoDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: suspend (url: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(user.profilePhotoUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        error = validatePhotoUrl(url.trim())
        if (error != null || busy) return
        busy = true
        scope.launch {
            try {
                onSave(url.trim())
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

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Change photo") },
        text = {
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
        },
        confirmButton = { JACpotButton("Save", onClick = ::submit) },
        dismissButton = { JACpotButton("Cancel", onClick = onDismiss, style = ButtonStyle.Text) },
    )
}
