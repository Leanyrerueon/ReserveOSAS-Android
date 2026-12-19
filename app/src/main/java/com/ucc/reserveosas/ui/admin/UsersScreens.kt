package com.ucc.reserveosas.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.admin.UsersViewModel
import com.ucc.reserveosas.model.AdminUser
import com.ucc.reserveosas.model.CampusOption
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.OutlinedButton
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.Tone
import com.ucc.reserveosas.ui.theme.webColors

/**
 * Phase 2f-3: the website's User Management page (views/admin/users) on a phone. The toolbar
 * (search, role, campus, status, "Showing a–b of n users", Clear, "+ Add User"), the pager, and a
 * card per user with Edit / Reset Password / Deactivate. Add and Edit open [UserFormScreen]
 * (the website's modal). [currentUserId]: no Deactivate on your own card.
 */
@Composable
fun UsersScreen(vm: UsersViewModel, campuses: List<CampusOption>, currentUserId: Int, onBack: () -> Unit, onOpenUser: (Int?) -> Unit) {
    LaunchedEffect(Unit) { vm.openList() }
    var confirm by rememberSaveable { mutableStateOf<Pair<String, Int>?>(null) }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("User Management", onBack, subtitle = "Create staff/admin accounts, edit existing users, and manage account status.")
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            vm.message?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearMessages) } }
            vm.listError?.let { e -> item { MessageBox(e, isError = true) } }
            item {
                AdminToolbar {
                    AdminSearch(vm.query, vm::setSearch, "Search name or email…", Modifier.fillMaxWidth())
                    DropdownField(
                        label = "Role",
                        selectedText = vm.roleFilter?.let(vm::roleLabel) ?: "All roles",
                        items = listOf<String?>(null) + vm.roles.map { it.key },
                        itemText = { it?.let(vm::roleLabel) ?: "All roles" },
                        onSelect = vm::filterByRole,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                            items = listOf("") + campuses.map { it.id.toString() } + "0",
                            itemText = campusText,
                            onSelect = vm::filterByCampus,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    DropdownField(
                        label = "Status",
                        selectedText = when (vm.statusFilter) { "active" -> "Active"; "inactive" -> "Inactive"; else -> "All statuses" },
                        items = listOf(null, "active", "inactive"),
                        itemText = { when (it) { "active" -> "Active"; "inactive" -> "Inactive"; else -> "All statuses" } },
                        onSelect = vm::filterByStatus,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) { AdminCount(vm.countText) }
                        if (vm.filtersOn) AdminLink("Clear", vm::clearFilters)
                        Button(onClick = { onOpenUser(null) }) { Text("+ Add User") }
                    }
                }
            }
            item { AdminPager(vm.page, vm.totalPages, vm::goToPage, enabled = !vm.loading) }
            when {
                vm.loading && vm.items.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.items.isEmpty() -> item { AdminEmpty("No users match your search.") }
                else -> items(vm.items, key = { it.id }) { u ->
                    UserCard(
                        u, vm.roleLabel(u.role), self = u.id == currentUserId, busy = vm.actingId != null,
                        acting = vm.actingId == u.id,
                        onEdit = { onOpenUser(u.id) },
                        onReset = { confirm = "reset" to u.id },
                        onToggle = { confirm = "toggle" to u.id },
                    )
                }
            }
            if (vm.items.isNotEmpty()) item { AdminPager(vm.page, vm.totalPages, vm::goToPage, enabled = !vm.loading) }
        }
    }

    confirm?.let { (what, id) ->
        val u = vm.items.firstOrNull { it.id == id }
        if (u == null) { confirm = null; return@let }
        val close = { confirm = null }
        when (what) {
            "reset" -> AlertDialog(
                onDismissRequest = close,
                title = { Text("Reset password?") },
                text = { Text("A new temporary password will be generated for ${u.email}.") },
                confirmButton = { TextButton(onClick = { close(); vm.resetPassword(u) }) { Text("Reset password") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
            else -> AlertDialog(
                onDismissRequest = close,
                title = { Text(if (u.is_active) "Deactivate this account?" else "Activate this account?") },
                text = { Text(if (u.is_active) "They will be signed out and blocked until activated again." else "They will be able to sign in again.") },
                confirmButton = {
                    TextButton(onClick = { close(); vm.toggleActive(u) }) {
                        Text(if (u.is_active) "Deactivate" else "Activate", color = if (u.is_active) MaterialTheme.webColors.danger else MaterialTheme.webColors.activeText)
                    }
                },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }
    }
    vm.tempPassword?.let { (forEmail, password) -> TempPasswordDialog(forEmail, password, vm::dismissTempPassword) }
}

/** .admin-card for a person: avatar, name, email, Active/Inactive badge, role chip, Campus, buttons. */
@Composable
private fun UserCard(
    u: AdminUser, roleLabel: String, self: Boolean, busy: Boolean, acting: Boolean,
    onEdit: () -> Unit, onReset: () -> Unit, onToggle: () -> Unit,
) {
    AdminCard(
        actions = {
            if (acting) CircularProgressIndicator(Modifier.padding(4.dp).widthIn(max = 20.dp), strokeWidth = 2.dp)
            else {
                AdminBtn("Edit", enabled = !busy, onClick = onEdit)
                AdminBtn("Reset Password", enabled = !busy, onClick = onReset)
                // No Deactivate on your own card, so you can't lock yourself out (as on the website).
                if (!self) AdminBtn(
                    if (u.is_active) "Deactivate" else "Activate",
                    if (u.is_active) AdminBtnStyle.Danger else AdminBtnStyle.Primary,
                    enabled = !busy, onClick = onToggle,
                )
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminAvatar(inactive = !u.is_active)
            AdminTitle(u.full_name ?: u.email, u.email, Modifier.weight(1f))
            Badge(if (u.is_active) "Active" else "Inactive", if (u.is_active) Tone.Success else Tone.Danger)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AdminChip(u.role_label ?: roleLabel)
            if (u.must_change_password) Badge("Temporary password", Tone.Pending)
            if (self) Badge("You", Tone.Info)
        }
        AdminMeta("Campus", u.campus_name ?: "—")
    }
}

/**
 * The website's Add / Edit User modal, as a screen. [userId] null = new account. [currentUserId]:
 * the signed-in Super Admin, who can't change their own role (the server checks too).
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
    val u = vm.editing
    val busy = vm.saving != null
    val self = u?.id == currentUserId
    val web = MaterialTheme.webColors
    val guessed = u != null && u.first_name.isNullOrBlank() && u.last_name.isNullOrBlank()

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        ScreenHeader(if (vm.editingNew) "Add User" else "Edit User", onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            ) {
                OutlinedTextField(vm.firstName, { vm.firstName = it.take(50) }, label = { Text("First Name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(vm.middleName, { vm.middleName = it.take(50) }, label = { Text("Middle Name (optional)") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(vm.lastName, { vm.lastName = it.take(50) }, label = { Text("Last Name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                if (guessed) {
                    Text("This older account only had a full name; the parts were guessed. Check them before saving.", fontSize = 12.5.sp, color = web.muted)
                }
                OutlinedTextField(
                    vm.email, { vm.email = it.trim() }, label = { Text("Email") }, singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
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
                    label = "Campus",
                    selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "— none —",
                    items = (if (vm.campusRequired) emptyList() else listOf<Int?>(null)) + campuses.map { it.id },
                    itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "— none —" },
                    onSelect = { vm.campusId = it },
                    enabled = !busy,
                    supportingText = "Required except for Faculty Adviser and Super Admin",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.editingNew) {
                    Text(
                        "A temporary password will be generated and shown once after saving. Share it with the user directly.",
                        fontSize = 12.5.sp, color = web.muted,
                    )
                }
                vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    BusyButton(
                        text = if (vm.saving == "save") "Saving…" else "Save",
                        busy = vm.saving == "save",
                        enabled = !busy,
                        onClick = { vm.save(onBack) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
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
