package com.ucc.reserveosas.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.admin.UsersViewModel
import com.ucc.reserveosas.model.AdminUser
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.Tone

/** Screen 8b: User Management (Super Admin). [onOpenUser] null = add a new account. */
@Composable
fun UsersScreen(vm: UsersViewModel, campuses: List<CampusOption>, onBack: () -> Unit, onOpenUser: (Int?) -> Unit) {
    LaunchedEffect(Unit) { vm.openList() }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Users", onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = vm.query,
                onValueChange = vm::setSearch,
                placeholder = { Text("Search name or email") },
                singleLine = true,
                trailingIcon = { if (vm.query.isNotEmpty()) TextButton(onClick = { vm.setSearch("") }) { Text("Clear") } },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownField(
                    label = "Role",
                    selectedText = vm.roleFilter?.let(vm::roleLabel) ?: "All roles",
                    items = listOf<String?>(null) + vm.roles.map { it.key },
                    itemText = { it?.let(vm::roleLabel) ?: "All roles" },
                    onSelect = vm::filterByRole,
                    modifier = Modifier.weight(1f),
                )
                DropdownField(
                    label = "Status",
                    selectedText = when (vm.statusFilter) { "active" -> "Active"; "inactive" -> "Inactive"; else -> "All" },
                    items = listOf(null, "active", "inactive"),
                    itemText = { when (it) { "active" -> "Active"; "inactive" -> "Inactive"; else -> "All" } },
                    onSelect = vm::filterByStatus,
                    modifier = Modifier.weight(1f),
                )
            }
            if (campuses.isNotEmpty()) {
                val campusText = { key: String ->
                    when (key) {
                        "" -> "All campuses"
                        "0" -> "No campus"
                        else -> campuses.firstOrNull { it.id.toString() == key }?.name ?: key
                    }
                }
                DropdownField(
                    label = "Campus",
                    selectedText = campusText(vm.campusFilter),
                    items = listOf("", "0") + campuses.map { it.id.toString() },
                    itemText = campusText,
                    onSelect = vm::filterByCampus,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${vm.total} account${if (vm.total == 1) "" else "s"}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Button(onClick = { onOpenUser(null) }) { Text("Add user") }
            }
            vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }
            vm.listError?.let { MessageBox(it, isError = true) }
        }
        when {
            vm.loading && vm.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            vm.items.isEmpty() -> Text(
                "No accounts match.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(vm.items, key = { it.id }) { u -> UserCard(u) { onOpenUser(u.id) } }
                if (vm.hasMore) {
                    item {
                        LaunchedEffect(vm.items.size) { vm.loadMore() }
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }

    vm.tempPassword?.let { (forEmail, password) -> TempPasswordDialog(forEmail, password, vm::dismissTempPassword) }
}

@Composable
private fun UserCard(u: AdminUser, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(u.full_name ?: u.email, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(u.email, style = MaterialTheme.typography.bodyMedium)
            Text(
                listOfNotNull(u.role_label ?: u.role, u.campus_name ?: "No campus").joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!u.is_active) Badge("Inactive", Tone.Danger)
                if (u.must_change_password) Badge("Temporary password", Tone.Pending)
                if (u.email_verified == false) Badge("Email not confirmed", Tone.Info)
            }
        }
    }
}

/**
 * Add or edit an account. [userId] null = new account. [currentUserId]: the signed-in Super Admin,
 * who can't deactivate themselves (the server checks too).
 */
@Composable
fun UserFormScreen(
    vm: UsersViewModel,
    userId: Int?,
    currentUserId: Int,
    campuses: List<CampusOption>,
    onBack: () -> Unit,
) {
    LaunchedEffect(userId) { vm.openForm(userId?.let(vm::userById)) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val u = vm.editing
    val busy = vm.saving != null
    val self = u?.id == currentUserId

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        ScreenHeader(if (vm.editingNew) "Add user" else "Edit user", onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                if (vm.editingNew) {
                    Text(
                        "The account gets a temporary password, shown once after saving. They must change it when they first sign in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (u != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Badge(if (u.is_active) "Active" else "Inactive", if (u.is_active) Tone.Success else Tone.Danger)
                        if (u.must_change_password) Badge("Temporary password", Tone.Pending)
                        if (u.email_verified == false) Badge("Email not confirmed", Tone.Info)
                        if (self) Badge("You", Tone.Info)
                    }
                }
                OutlinedTextField(vm.firstName, { vm.firstName = it.take(50) }, label = { Text("First name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(vm.middleName, { vm.middleName = it.take(50) }, label = { Text("Middle name (optional)") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(vm.lastName, { vm.lastName = it.take(50) }, label = { Text("Last name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    vm.email, { vm.email = it.trim() }, label = { Text("Email") }, singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    supportingText = (if (!vm.editingNew) "If you change it, the old address is told by email." else null)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownField(
                    label = "Role",
                    selectedText = vm.roleLabel(vm.role),
                    items = vm.roles.map { it.key },
                    itemText = vm::roleLabel,
                    onSelect = { vm.role = it },
                    enabled = !busy && !self,
                    supportingText = if (self) "You can't change your own role. Ask another administrator." else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownField(
                    label = if (vm.campusRequired) "Campus" else "Campus (optional for this role)",
                    selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "No campus",
                    items = (if (vm.campusRequired) emptyList() else listOf<Int?>(null)) + campuses.map { it.id },
                    itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "No campus" },
                    onSelect = { vm.campusId = it },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
                BusyButton(
                    text = if (vm.saving == "save") "Saving…" else if (vm.editingNew) "Create account" else "Save changes",
                    busy = vm.saving == "save",
                    enabled = !busy,
                    onClick = { vm.save(onBack) },
                )
                if (u != null) {
                    OutlinedButton(onClick = { confirm = "reset" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (vm.saving == "reset") "Resetting…" else "Reset password")
                    }
                    if (!self) {
                        OutlinedButton(onClick = { confirm = "toggle" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (vm.saving == "toggle") "Saving…" else if (u.is_active) "Deactivate account" else "Activate account",
                                color = if (u.is_active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    when (confirm) {
        "reset" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Reset the password?") },
            text = { Text("${u?.email ?: "The account"} gets a new temporary password, shown once, and is signed out everywhere.") },
            confirmButton = { TextButton(onClick = { confirm = null; vm.resetPassword(onBack) }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        "toggle" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (u?.is_active == true) "Deactivate this account?" else "Activate this account?") },
            text = {
                Text(
                    if (u?.is_active == true) "They can no longer sign in, on the website or in the app, until the account is activated again."
                    else "They can sign in again."
                )
            },
            confirmButton = { TextButton(onClick = { confirm = null; vm.toggleActive(onBack) }) { Text(if (u?.is_active == true) "Deactivate" else "Activate") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

/** Shows a temporary password once, with a Copy button. */
@Composable
private fun TempPasswordDialog(forEmail: String, password: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},   // Only the button closes it, so it isn't lost by a stray tap.
        title = { Text("Temporary password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("For $forEmail. Share it with them now: it won't be shown again. They must change it when they first sign in.")
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        Text(
                            password,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Temporary password", password))
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (copied) "Copied" else "Copy password") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
