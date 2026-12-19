package com.ucc.reserveosas.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.admin.SystemAdminViewModel
import com.ucc.reserveosas.model.AdminHoliday
import com.ucc.reserveosas.model.AdminNotice
import com.ucc.reserveosas.model.AdminSetting
import com.ucc.reserveosas.model.AuditEntry
import com.ucc.reserveosas.model.labelMap
import com.ucc.reserveosas.ui.components.DateField
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.PageTabs
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.Tone
import java.time.LocalDate

// ============================== Notices ==============================

/** Super Admin: post, edit and delete the Updates & Notices everyone sees (screen 8d). */
@Composable
fun NoticesAdminScreen(vm: SystemAdminViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.loadNotices() }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }   // 0 = new
    val list = vm.notices
    val types = list?.types.labelMap()
    val audiences = list?.audiences.labelMap()

    Page("Notices (admin)", vm, onBack, onAdd = { vm.clearMessages(); editing = 0 }, addLabel = "Post a notice",
        intro = "Notices appear under Updates & Notices for the chosen audience, pinned ones first. Drafts are not shown yet.",
        empty = list != null && list.items.isNullOrEmpty(), loadingFirst = list == null && vm.loading) {
        items(list?.items.orEmpty(), key = { it.notice_id }) { n -> NoticeCard(n, types, audiences) { vm.clearMessages(); editing = n.notice_id } }
    }

    editing?.let { id ->
        NoticeDialog(vm, list?.items?.firstOrNull { it.notice_id == id }, types, audiences) { editing = null }
    }
}

@Composable
private fun NoticeCard(n: AdminNotice, types: Map<String, String>, audiences: Map<String, String>, onClick: () -> Unit) {
    ClickCard(onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (n.is_pinned) Badge("Pinned", Tone.Pending)
            Badge(types[n.notice_type] ?: n.notice_type ?: "Notice", if (n.notice_type == "maintenance") Tone.Danger else Tone.Info)
            Badge(if (n.is_published) "Published" else "Draft", if (n.is_published) Tone.Success else Tone.Pending)
            n.version_label?.takeIf { it.isNotBlank() }?.let { Badge(it, Tone.Info) }
        }
        Text(n.title ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Small(n.body.orEmpty().take(160) + if ((n.body?.length ?: 0) > 160) "…" else "")
        Small(
            listOfNotNull(
                audiences[n.audience] ?: n.audience,
                n.show_until?.let { "until ${RequestFormat.date(it)}" },
                n.read_count?.let { "read by $it" },
                n.created_by_name,
                RequestFormat.timestamp(n.created_at).ifEmpty { null },
            ).joinToString(" · ")
        )
    }
}

@Composable
private fun NoticeDialog(vm: SystemAdminViewModel, n: AdminNotice?, types: Map<String, String>, audiences: Map<String, String>, onClose: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(n?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(n?.body.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(n?.notice_type ?: "notice") }
    var audience by rememberSaveable { mutableStateOf(n?.audience ?: "all") }
    var version by rememberSaveable { mutableStateOf(n?.version_label.orEmpty()) }
    var until by rememberSaveable { mutableStateOf(n?.show_until.orEmpty()) }
    var pinned by rememberSaveable { mutableStateOf(n?.is_pinned ?: false) }
    var published by rememberSaveable { mutableStateOf(n?.is_published ?: true) }
    var markUnread by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()

    FormDialog(
        vm, if (n == null) "Post a notice" else "Edit notice", title.isNotBlank() && body.isNotBlank(),
        saveLabel = if (n == null && published) "Post" else "Save",
        onSave = {
            vm.saveNotice(
                n?.notice_id,
                mapOf(
                    "title" to title.trim(), "body" to body.trim(), "notice_type" to type, "audience" to audience,
                    "version_label" to version.trim(), "show_until" to until, "is_pinned" to pinned, "is_published" to published,
                ),
                markUnread, onClose,
            )
        },
        onClose = onClose,
        extraButton = {
            if (n != null) {
                TextButton(onClick = { confirmDelete = true }, enabled = vm.busy == null) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        },
    ) {
        OutlinedTextField(title, { title = it.take(150) }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(body, { body = it.take(5000) }, label = { Text("Message") }, minLines = 4, modifier = Modifier.fillMaxWidth())
        DropdownField("Type", types[type] ?: type, types.keys.toList(), { types[it] ?: it }, { type = it }, modifier = Modifier.fillMaxWidth())
        DropdownField("Who sees it", audiences[audience] ?: audience, audiences.keys.toList(), { audiences[it] ?: it }, { audience = it }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(version, { version = it.take(20) }, label = { Text("Version (optional, e.g. v1.4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        DateField("Show until (optional)", until, { until = it }, earliest = today, latest = today.plusYears(2), clearable = true, modifier = Modifier.fillMaxWidth())
        CheckRow("Pin to the top", pinned) { pinned = it }
        CheckRow("Published (unticked = draft, not shown)", published) { published = it }
        if (n != null) CheckRow("Show as new again to everyone", markUnread) { markUnread = it }
    }

    if (confirmDelete && n != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this notice?") },
            text = { Text("\u201c${n.title}\u201d is removed for everyone. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteNotice(n.notice_id); onClose() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

// ============================== Holidays ==============================

/** Super Admin: holidays and closed dates per year, and the holiday feed (screen 8d). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidaysScreen(vm: SystemAdminViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.loadHolidays() }
    var adding by rememberSaveable { mutableStateOf(false) }
    var feedOpen by rememberSaveable { mutableStateOf(false) }
    var typeFor by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmRemove by rememberSaveable { mutableStateOf<Int?>(null) }
    val h = vm.holidays
    val types = h?.types.labelMap()

    Page("Holidays", vm, onBack, onAdd = { vm.clearMessages(); adding = true }, addLabel = "Add a date",
        intro = "Requests can't be filed on these dates (regional holidays are shown but don't block). " +
            "Dates from the feed can be hidden or re-typed; dates you add can be removed.",
        empty = h != null && h.items.isNullOrEmpty(), loadingFirst = h == null && vm.loading) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(vm.holidayYears.toList()) { y ->
                    FilterChip(selected = vm.holidayYear == y, onClick = { vm.loadHolidays(y) }, label = { Text(y.toString()) })
                }
            }
        }
        if (h != null) {
            item {
                ClickCard({ vm.clearMessages(); feedOpen = true }) {
                    Text("Holiday feed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Small(if (h.enabled == true) "On: Philippine holidays are added automatically." else "Off: only the dates you add are used.")
                    h.last_sync?.let { Small("Last sync: ${RequestFormat.timestamp(it).ifEmpty { it }}") }
                    h.last_error?.takeIf { it.isNotBlank() }?.let { Text("Last error: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::syncHolidays, enabled = vm.busy == null && h.enabled == true) {
                            Text(if (vm.busy == "sync") "Syncing…" else "Sync now")
                        }
                        TextButton(onClick = { vm.clearMessages(); feedOpen = true }) { Text("Feed settings") }
                    }
                }
            }
        }
        items(h?.items.orEmpty(), key = { it.holiday_id }) { d ->
            HolidayCard(d, types, vm.busy, onType = { vm.clearMessages(); typeFor = d.holiday_id }, onRemove = { confirmRemove = d.holiday_id },
                onRestore = { vm.restoreHoliday(d.holiday_id) })
        }
    }

    if (adding) AddHolidayDialog(vm, types) { adding = false }
    if (feedOpen && h != null) FeedDialog(vm, h.enabled == true, h.feed_url.orEmpty()) { feedOpen = false }
    typeFor?.let { id ->
        val d = h?.items?.firstOrNull { it.holiday_id == id }
        if (d != null) {
            var type by rememberSaveable(id) { mutableStateOf(d.holiday_type ?: "regular") }
            FormDialog(vm, "Change type", true, onSave = { vm.changeHolidayType(id, type) { typeFor = null } }, onClose = { typeFor = null }) {
                Text("${RequestFormat.date(d.holiday_date)}: ${d.name}", style = MaterialTheme.typography.bodyMedium)
                DropdownField("Type", types[type] ?: type, types.keys.toList(), { types[it] ?: it }, { type = it }, modifier = Modifier.fillMaxWidth())
                if (d.fromFeed) Small("The feed won't change this type back on the next sync.")
            }
        }
    }
    confirmRemove?.let { id ->
        val d = h?.items?.firstOrNull { it.holiday_id == id }
        if (d != null) {
            AlertDialog(
                onDismissRequest = { confirmRemove = null },
                title = { Text(if (d.fromFeed) "Hide this holiday?" else "Remove this date?") },
                text = { Text(if (d.fromFeed) "It stays hidden after the next sync; you can restore it." else "Requests can be filed on this date again.") },
                confirmButton = { TextButton(onClick = { confirmRemove = null; vm.removeHoliday(id) }) { Text(if (d.fromFeed) "Hide" else "Remove") } },
                dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancel") } },
            )
        }
    }
}

@Composable
private fun HolidayCard(d: AdminHoliday, types: Map<String, String>, busy: String?, onType: () -> Unit, onRemove: () -> Unit, onRestore: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(RequestFormat.date(d.holiday_date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(d.name ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Badge(types[d.holiday_type] ?: d.holiday_type ?: "", if (d.holiday_type == "regional") Tone.Info else Tone.Pending)
                Badge(if (d.fromFeed) "From the feed" else "Added by ${d.created_by_name ?: "OSAS"}", Tone.Info)
                if (d.is_hidden) Badge("Hidden", Tone.Danger)
            }
            Row {
                TextButton(onClick = onType, enabled = busy == null) { Text("Change type") }
                if (d.is_hidden) {
                    TextButton(onClick = onRestore, enabled = busy == null) { Text(if (busy == "restore:${d.holiday_id}") "Restoring…" else "Restore") }
                } else {
                    TextButton(onClick = onRemove, enabled = busy == null) {
                        Text(if (busy == "remove:${d.holiday_id}") "Saving…" else if (d.fromFeed) "Hide" else "Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddHolidayDialog(vm: SystemAdminViewModel, types: Map<String, String>, onClose: () -> Unit) {
    var date by rememberSaveable { mutableStateOf("") }
    var range by rememberSaveable { mutableStateOf(false) }
    var end by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("closed") }
    val first = LocalDate.of(vm.holidayYears.first, 1, 1)
    val last = LocalDate.of(vm.holidayYears.last, 12, 31)
    FormDialog(
        vm, "Add a date", date.isNotEmpty() && name.isNotBlank() && (!range || end.isNotEmpty()),
        onSave = { vm.addHoliday(date, if (range) end else null, name, type, onClose) },
        onClose = onClose,
    ) {
        DateField(if (range) "From" else "Date", date, { date = it }, earliest = first, latest = last, modifier = Modifier.fillMaxWidth())
        CheckRow("Several days (e.g. a school break)", range) { range = it }
        if (range) {
            DateField("To", end, { end = it }, earliest = runCatching { LocalDate.parse(date) }.getOrDefault(first), latest = last, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Name (e.g. Christmas break)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        DropdownField("Type", types[type] ?: type, types.keys.toList(), { types[it] ?: it }, { type = it }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun FeedDialog(vm: SystemAdminViewModel, enabled: Boolean, feedUrl: String, onClose: () -> Unit) {
    var on by rememberSaveable { mutableStateOf(enabled) }
    var url by rememberSaveable { mutableStateOf(feedUrl) }
    FormDialog(vm, "Holiday feed", !on || url.isNotBlank(), onSave = { vm.saveHolidaySettings(on, url, onClose) }, onClose = onClose) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Add holidays from the feed automatically", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = { on = it })
        }
        OutlinedTextField(url, { url = it.trim() }, label = { Text("Calendar feed address (.ics)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        Small("The default is Google's public calendar of Philippine holidays.")
    }
}

// ============================== Settings ==============================

/** Super Admin: system settings (lead times, file sizes, timeouts, data retention) and the clean-up (screen 8d). */
@Composable
fun SettingsAdminScreen(vm: SystemAdminViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.loadSettings() }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmCleanup by rememberSaveable { mutableStateOf(false) }
    val s = vm.settings

    Page("System settings", vm, onBack, onAdd = null, addLabel = "",
        intro = "Every value is a whole number. The server checks each one's allowed range. Database and file backups stay on the website.",
        empty = s != null && s.items.isNullOrEmpty(), loadingFirst = s == null && vm.loading) {
        items(s?.items.orEmpty(), key = { it.setting_key }) { st ->
            ClickCard({ vm.clearMessages(); editing = st.setting_key }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(st.label ?: st.setting_key, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(st.setting_value ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                st.description?.takeIf { it.isNotBlank() }?.let { Small(it) }
            }
        }
        if (s != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Data clean-up", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Small("Removes what the retention settings above say is old enough. It also runs by itself; use this to run it now.")
                        OutlinedButton(onClick = { confirmCleanup = true }, enabled = vm.busy == null) {
                            Text(if (vm.busy == "cleanup") "Cleaning up…" else "Run clean-up now")
                        }
                    }
                }
            }
        }
    }

    editing?.let { key ->
        val st: AdminSetting? = s?.items?.firstOrNull { it.setting_key == key }
        if (st != null) {
            var value by rememberSaveable(key) { mutableStateOf(st.setting_value.orEmpty()) }
            FormDialog(vm, st.label ?: key, value.isNotBlank(), onSave = { vm.saveSetting(key, value) { editing = null } }, onClose = { editing = null }) {
                st.description?.takeIf { it.isNotBlank() }?.let { Small(it) }
                OutlinedTextField(
                    value, { v -> value = v.filter { it.isDigit() }.take(7) }, label = { Text("Value") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (confirmCleanup) {
        AlertDialog(
            onDismissRequest = { confirmCleanup = false },
            title = { Text("Run the clean-up now?") },
            text = { Text("Old data is deleted for good, following the retention settings. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirmCleanup = false; vm.runCleanup() }) { Text("Run clean-up") } },
            dismissButton = { TextButton(onClick = { confirmCleanup = false }) { Text("Cancel") } },
        )
    }
}

// ============================== Audit log ==============================

/** Super Admin: who did what, and when (screen 8d). Read-only, newest first. */
@Composable
fun AuditLogScreen(vm: SystemAdminViewModel, onBack: () -> Unit, onOpenRequest: (Int) -> Unit, onOpenReports: () -> Unit) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.openAudit() }
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Reports", onBack, subtitle = "Audit log — a record of significant actions taken across the system.")
        PageTabs(
            tabs = listOf("Monthly Summary" to null, "Audit Logs" to null),
            selected = 1,
            onSelect = { if (it == 0) onOpenReports() },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // .filter-bar: Search, Action, From, To, Reset (greyed out when nothing is filtered).
            item {
                AdminToolbar {
                    AdminSearch(vm.auditQuery, vm::filterAuditSearch, "Name, email or details", Modifier.fillMaxWidth())
                    DropdownField(
                        "Action", vm.auditAction?.let(::actionLabel) ?: "All actions", listOf<String?>(null) + vm.auditActions,
                        { it?.let(::actionLabel) ?: "All actions" }, vm::filterAuditAction, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DateField("From", vm.auditFrom, { vm.filterAuditDates(it, vm.auditTo) }, earliest = today.minusYears(5), latest = today, clearable = true, modifier = Modifier.weight(1f))
                        DateField("To", vm.auditTo, { vm.filterAuditDates(vm.auditFrom, it) }, earliest = today.minusYears(5), latest = today, clearable = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(onClick = vm::resetAuditFilters, enabled = vm.auditFiltersOn, modifier = Modifier.fillMaxWidth()) { Text("Reset") }
                }
            }
            vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearMessages) } }
            item { AdminCount("${vm.auditTotal} entr${if (vm.auditTotal == 1) "y" else "ies"}") }
            when {
                vm.loading && vm.auditItems.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.auditItems.isEmpty() -> item { AdminEmpty("No audit log entries yet.") }
                else -> {
                    item { AdminPager(vm.auditPage, vm.auditTotalPages, vm::auditGoTo, enabled = !vm.loading) }
                    items(vm.auditItems, key = { it.audit_id }) { e -> AuditCard(e, onOpenRequest) }
                    item { AdminPager(vm.auditPage, vm.auditTotalPages, vm::auditGoTo, enabled = !vm.loading) }
                }
            }
        }
    }
}

/** "activity_request_created" → "activity request created", as the website shows it. */
private fun actionLabel(action: String): String = action.replace('_', ' ')

/** One row of the website's audit table (Date & Time, User, Action, Details, IP Address, details link) as a card. */
@Composable
private fun AuditCard(e: AuditEntry, onOpenRequest: (Int) -> Unit) {
    AdminCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AdminChip(actionLabel(e.action.orEmpty()))
            Text(
                RequestFormat.timestamp(e.created_at), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f),
            )
        }
        AdminMeta("User", e.full_name ?: "Unknown/deleted user")
        e.details?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        e.ip_address?.takeIf { it.isNotBlank() }?.let { AdminMeta("IP Address", it) }
        e.related_request_id?.let { id -> AdminLink("Details ›") { onOpenRequest(id) } }
    }
}

// ============================== Shared ==============================

/** A list page: header, intro, Add button, messages, then [content] (or a spinner / empty text). */
@Composable
private fun Page(
    title: String,
    vm: SystemAdminViewModel,
    onBack: () -> Unit,
    onAdd: (() -> Unit)?,
    addLabel: String,
    intro: String,
    empty: Boolean,
    loadingFirst: Boolean,
    content: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(title, onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item { Small(intro) }
            if (onAdd != null) item { Button(onClick = onAdd, enabled = vm.busy == null) { Text(addLabel) } }
            vm.message?.let { item { MessageBox(it, isError = false, onDismiss = vm::clearMessages) } }
            vm.error?.let { item { MessageBox(it, isError = true, onDismiss = vm::clearMessages) } }
            when {
                loadingFirst -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                else -> {
                    content()
                    if (empty) item { Text("Nothing here yet.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(24.dp)) }
                }
            }
        }
    }
}

/** An add/edit dialog: scrollable fields, the server's error, Save (and an optional extra button, e.g. Delete). */
@Composable
private fun FormDialog(
    vm: SystemAdminViewModel,
    title: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onClose: () -> Unit,
    saveLabel: String = "Save",
    extraButton: (@Composable () -> Unit)? = null,
    fields: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (vm.busy == null) onClose() },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fields()
                vm.error?.let { MessageBox(it, isError = true) }
            }
        },
        confirmButton = {
            Row {
                extraButton?.invoke()
                TextButton(onClick = onSave, enabled = canSave && vm.busy == null) { Text(if (vm.busy == "save") "Saving…" else saveLabel) }
            }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = vm.busy == null) { Text("Cancel") } },
    )
}

@Composable
private fun ClickCard(onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Small(text: String) {
    if (text.isBlank()) return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
