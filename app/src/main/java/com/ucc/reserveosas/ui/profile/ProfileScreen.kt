package com.ucc.reserveosas.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.model.User
import com.ucc.reserveosas.profile.ProfileViewModel
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.PasswordField
import com.ucc.reserveosas.ui.components.RemoteImage
import com.ucc.reserveosas.ui.components.ScreenHeader

/**
 * Screen 9: My profile. [onUser] receives the updated user after each change (the session keeps it).
 * The profile picture is not available for OSAS accounts (website rule).
 */
@Composable
fun ProfileScreen(
    vm: ProfileViewModel,
    user: User,
    onBack: () -> Unit,
    onUser: (User) -> Unit,
    onChangePassword: () -> Unit,
) {
    LaunchedEffect(user.id) { vm.open(user) }
    val busy = vm.busy != null
    val isOsas = user.role == "osas_staff" || user.role == "osas_admin"
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPhoto(uri, onUser)
    }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        ScreenHeader("My profile", onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                // Who you are
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Avatar(user)
                    Column {
                        Text(user.full_name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(user.role_label, user.campus_name).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                        Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }
                vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }

                if (!isOsas) {
                    Section("Profile picture") {
                        Text("JPG, PNG or WEBP, up to the size OSAS allows (2 MB by default).", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pickPhoto.launch("image/*") }, enabled = !busy) {
                                Text(if (vm.busy == "photo") "Uploading…" else if (user.photo_url != null) "Change picture" else "Choose picture")
                            }
                            if (user.photo_url != null) {
                                TextButton(onClick = { confirmRemove = true }, enabled = !busy) {
                                    Text(if (vm.busy == "remove") "Removing…" else "Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                Section("Name") {
                    OutlinedTextField(vm.firstName, { vm.firstName = it.take(50) }, label = { Text("First name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(vm.middleName, { vm.middleName = it.take(50) }, label = { Text("Middle name (optional)") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(vm.lastName, { vm.lastName = it.take(50) }, label = { Text("Last name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    BusyButton(if (vm.busy == "name") "Saving…" else "Save name", busy = vm.busy == "name", enabled = !busy, onClick = { vm.saveName(onUser) })
                }

                Section("Email") {
                    OutlinedTextField(
                        vm.email, { vm.email = it.trim().take(150) }, label = { Text("Email") }, singleLine = true, enabled = !busy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
                    )
                    if (!vm.email.equals(user.email, ignoreCase = true)) {
                        PasswordField(vm.currentPassword, { vm.currentPassword = it }, label = "Current password", enabled = !busy)
                        Text("Your old address will be told about the change.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BusyButton(if (vm.busy == "email") "Saving…" else "Change email", busy = vm.busy == "email", enabled = !busy, onClick = { vm.saveEmail(onUser) })
                    }
                }

                Section("Password") {
                    Text("Changing it signs you out on your other devices and on the website.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = onChangePassword, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Change password") }
                }
            }
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove your profile picture?") },
            text = { Text("Your initials are shown instead.") },
            confirmButton = { TextButton(onClick = { confirmRemove = false; vm.removePhoto(onUser) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

/**
 * The profile picture, or initials. The address is rebuilt from the app's own server address
 * (photo_url comes from APP_URL in the hosting .env, which may be out of date).
 */
@Composable
fun Avatar(user: User, size: Int = 64) {
    val file = user.photo_url?.substringAfterLast('/')?.substringBefore('?')?.takeIf { it.isNotBlank() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        if (file != null) {
            RemoteImage(Api.WEB_URL + "uploads/avatars/" + file, "Profile picture", size.dp)
        } else {
            val initials = listOfNotNull(user.first_name ?: user.full_name, user.last_name)
                .mapNotNull { it.trim().firstOrNull()?.uppercaseChar() }.joinToString("").take(2)
            Text(initials, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
