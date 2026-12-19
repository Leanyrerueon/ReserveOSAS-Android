package com.ucc.reserveosas.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.FormHint
import com.ucc.reserveosas.ui.components.LabeledField
import com.ucc.reserveosas.ui.theme.webColors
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

    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val web = MaterialTheme.webColors
    val uri = LocalUriHandler.current

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        ScreenHeader("My Profile", onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            ) {
                vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }
                vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }

                // .profile-summary: the picture (with + to change it), name, role badge, email and campus.
                ProfileCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Box {
                            Avatar(user, size = 96)
                            if (!isOsas) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(web.activeGreen)
                                        .border(2.dp, web.card, CircleShape)
                                        .clickable(enabled = !busy) { pickPhoto.launch("image/*") },
                                ) {
                                    if (vm.busy == "photo") CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                    else Text("+", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(user.full_name, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                        Text(
                            user.role_label ?: user.role,
                            fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = web.activeText,
                            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).background(web.activeLight).padding(horizontal = 12.dp, vertical = 3.dp),
                        )
                        if (!isOsas && user.photo_url != null) {
                            Text(
                                if (vm.busy == "remove") "Removing…" else "Remove photo",
                                fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = web.danger,
                                modifier = Modifier.padding(top = 8.dp).clickable(enabled = !busy) { confirmRemove = true },
                            )
                        }
                        if (!isOsas) {
                            Text("JPG, PNG or WEBP, up to 2 MB.", fontSize = 12.sp, color = web.muted, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    HorizontalDivider(color = web.border, modifier = Modifier.padding(vertical = 14.dp))
                    SummaryRow("Email", user.email)
                    SummaryRow("Campus", user.campus_name ?: "All campuses")
                }

                // .profile-collapsible "Account settings": name, email, password.
                ProfileCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { settingsOpen = !settingsOpen }.padding(vertical = 2.dp),
                    ) {
                        Text("Account settings", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Icon(
                            AppIcons.ChevronRight, if (settingsOpen) "Hide" else "Show", tint = web.muted,
                            modifier = Modifier.size(20.dp).rotate(if (settingsOpen) 90f else 0f),
                        )
                    }
                    if (settingsOpen) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 16.dp)) {
                            LabeledField("First name") {
                                OutlinedTextField(vm.firstName, { vm.firstName = it.take(50) }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                            }
                            LabeledField("Middle name (optional)") {
                                OutlinedTextField(vm.middleName, { vm.middleName = it.take(50) }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                            }
                            LabeledField("Last name") {
                                OutlinedTextField(vm.lastName, { vm.lastName = it.take(50) }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                            }
                            BusyButton(if (vm.busy == "name") "Saving…" else "Save name", busy = vm.busy == "name", enabled = !busy, onClick = { vm.saveName(onUser) })

                            HorizontalDivider(color = web.border, modifier = Modifier.padding(vertical = 4.dp))
                            LabeledField("Email") {
                                OutlinedTextField(
                                    vm.email, { vm.email = it.trim().take(150) }, singleLine = true, enabled = !busy,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (!vm.email.equals(user.email, ignoreCase = true)) {
                                LabeledField("Current password", hint = "Enter your password to confirm the new email.") {
                                    PasswordField(vm.currentPassword, { vm.currentPassword = it }, label = "", enabled = !busy)
                                }
                                BusyButton(if (vm.busy == "email") "Saving…" else "Change email", busy = vm.busy == "email", enabled = !busy, onClick = { vm.saveEmail(onUser) })
                            }

                            HorizontalDivider(color = web.border, modifier = Modifier.padding(vertical = 4.dp))
                            Text("Change password", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            FormHint("Changing it signs you out on your other devices and on the website.")
                            OutlinedButton(onClick = onChangePassword, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Change password") }
                            Text(
                                "Forgot your current password? Email me a reset link",
                                fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = web.activeText,
                                modifier = Modifier.clickable { uri.openUri(Api.WEB_URL + "forgot-password") },
                            )
                        }
                    }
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
        modifier = Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.webColors.activeGreen),
    ) {
        if (file != null) {
            RemoteImage(Api.WEB_URL + "uploads/avatars/" + file, "Profile picture", size.dp)
        } else {
            val initials = listOfNotNull(user.first_name ?: user.full_name, user.last_name)
                .mapNotNull { it.trim().firstOrNull()?.uppercaseChar() }.joinToString("").take(2)
            Text(initials, fontSize = (size * 0.36f).sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

/** .profile-card: white, rounded, thin border, 20px padding. */
@Composable
private fun ProfileCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.webColors.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.webColors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

/** .profile-summary-details dt / dd */
@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.36.sp, color = MaterialTheme.webColors.muted, modifier = Modifier.width(80.dp).padding(top = 2.dp))
        Text(value, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
    }
}
