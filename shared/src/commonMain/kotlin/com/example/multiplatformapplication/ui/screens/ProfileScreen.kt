package com.example.multiplatformapplication.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.User
import com.example.multiplatformapplication.ui.components.Avatar
import com.example.multiplatformapplication.ui.components.ButtonStyle
import com.example.multiplatformapplication.ui.components.ChangePasswordDialog
import com.example.multiplatformapplication.ui.components.JACpotButton
import com.example.multiplatformapplication.ui.components.JACpotTextField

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
    onSaveName: (firstName: String, lastName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingName by remember { mutableStateOf(false) }
    var changingPassword by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(user)
        Text("${user.firstName} ${user.lastName}", style = MaterialTheme.typography.headlineMedium)
        Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        JACpotButton("Edit name", onClick = { editingName = true }, style = ButtonStyle.Outlined)
        JACpotButton("Change password", onClick = { changingPassword = true }, style = ButtonStyle.Outlined)
    }

    if (editingName) {
        EditNameDialog(
            user = user,
            onDismiss = { editingName = false },
            onSave = { first, last ->
                editingName = false
                onSaveName(first, last)
            },
        )
    }
    if (changingPassword) ChangePasswordDialog(onDismiss = { changingPassword = false })
}

@Composable
private fun EditNameDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: (firstName: String, lastName: String) -> Unit,
) {
    var firstName by remember { mutableStateOf(user.firstName) }
    var lastName by remember { mutableStateOf(user.lastName) }
    var submitted by remember { mutableStateOf(false) }
    val errors = if (submitted) validateName(firstName, lastName) else NameErrors()

    AlertDialog(
        onDismissRequest = onDismiss,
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
            }
        },
        confirmButton = {
            JACpotButton("Save", onClick = {
                submitted = true
                if (!validateName(firstName, lastName).any) onSave(firstName.trim(), lastName.trim())
            })
        },
        dismissButton = { JACpotButton("Cancel", onClick = onDismiss, style = ButtonStyle.Text) },
    )
}
