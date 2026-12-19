package com.ucc.reserveosas.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.ui.theme.webColors
import kotlinx.coroutines.launch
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

/**
 * Phase 2f-3c: the website's "Notices & Update Log" page. The "Post a notice" form on top (it
 * becomes "Edit notice" when a notice's Edit is tapped), then "All notices", pinned first.
 */
@Composable
fun NoticesAdminScreen(vm: SystemAdminViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.loadNotices() }
    var editId by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    val list = vm.notices
    val types = list?.types.labelMap()
    val audiences = list?.audiences.labelMap()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val editing = list?.items?.firstOrNull { it.notice_id == editId }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Notices & Update Log", onBack, subtitle = "Post system updates, maintenance windows and office notices. They appear under Notifications > Updates & Notices.")
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize().imePadding(),
        ) {
            vm.message?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearMessages) } }
            vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearMessages) } }
            item(key = "form:${editId ?: 0}") {
                NoticeForm(vm, editing, types, audiences, onDone = { editId = null }, onCancel = { editId = null })
            }
            item {
                Group("All notices", "${list?.items?.size ?: 0} notice${if (list?.items?.size == 1) "" else "s"}. Pinned first, then newest.") {}
            }
            when {
                list == null && vm.loading -> item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                list?.items.isNullOrEmpty() -> item { Note("No notices yet.") }
                else -> items(list?.items.orEmpty(), key = { it.notice_id }) { n ->
                    NoticeCard(
                        n, types, audiences, vm.busy,
                        onEdit = {
                            vm.clearMessages(); editId = n.notice_id
                            scope.launch { listState.animateScrollToItem(0) }
                        },
                        onDelete = { confirmDelete = n.notice_id },
                    )
                }
            }
        }
    }

    confirmDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this notice?") },
            text = { Text("It disappears from everyone's Updates & Notices tab.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; if (editId == id) editId = null; vm.deleteNotice(id) }) {
                    Text("Delete", color = MaterialTheme.webColors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

/** The "Post a notice" / "Edit notice" form ([n] null = a new notice). */
@Composable
private fun NoticeForm(
    vm: SystemAdminViewModel, n: AdminNotice?, types: Map<String, String>, audiences: Map<String, String>,
    onDone: () -> Unit, onCancel: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(n?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(n?.body.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(n?.notice_type ?: types.keys.firstOrNull() ?: "notice") }
    var audience by rememberSaveable { mutableStateOf(n?.audience ?: "all") }
    var version by rememberSaveable { mutableStateOf(n?.version_label.orEmpty()) }
    var until by rememberSaveable { mutableStateOf(n?.show_until.orEmpty()) }
    var pinned by rememberSaveable { mutableStateOf(n?.is_pinned ?: false) }
    var published by rememberSaveable { mutableStateOf(n?.is_published ?: true) }
    var markUnread by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val reset = { title = ""; body = ""; version = ""; until = ""; pinned = false; published = true; markUnread = false }

    Group(if (n == null) "Post a notice" else "Edit notice", "Users see a \"New\" count on the Updates & Notices tab until they open it. No email is sent.") {
        OutlinedTextField(title, { title = it.take(150) }, label = { Text("Title") }, placeholder = { Text("e.g. ReserveOSAS v1.1 is live") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            body, { body = it.take(5000) }, label = { Text("Message") }, minLines = 4,
            placeholder = { Text("What changed, or what users need to know. Line breaks are kept.") }, modifier = Modifier.fillMaxWidth(),
        )
        DropdownField("Type", types[type] ?: type, types.keys.toList(), { types[it] ?: it }, { type = it }, modifier = Modifier.fillMaxWidth())
        DropdownField("Who sees it", audiences[audience] ?: audience, audiences.keys.toList(), { audiences[it] ?: it }, { audience = it }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(version, { version = it.take(20) }, label = { Text("Version (optional, for updates)") }, placeholder = { Text("e.g. v1.1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        DateField("Show until (optional)", until, { until = it }, earliest = today, latest = today.plusYears(2), clearable = true, modifier = Modifier.fillMaxWidth())
        CheckRow("Pin to the top", pinned) { pinned = it }
        CheckRow("Published (untick to keep as a draft)", published) { published = it }
        if (n != null) CheckRow("Show as new to everyone again", markUnread) { markUnread = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (n != null) OutlinedButton(onClick = onCancel, enabled = vm.busy == null, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    vm.saveNotice(
                        n?.notice_id,
                        mapOf(
                            "title" to title.trim(), "body" to body.trim(), "notice_type" to type, "audience" to audience,
                            "version_label" to version.trim(), "show_until" to until, "is_pinned" to pinned, "is_published" to published,
                        ),
                        markUnread,
                    ) { reset(); onDone() }
                },
                enabled = vm.busy == null && title.isNotBlank() && body.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) { Text(if (vm.busy == "save") "Saving…" else if (n == null) "Post notice" else "Save changes") }
        }
    }
}

/** A row of the website's notices table: Posted, Title (Pinned), Type, Audience, Status, Seen by, Edit / Delete. */
@Composable
private fun NoticeCard(n: AdminNotice, types: Map<String, String>, audiences: Map<String, String>, busy: String?, onEdit: () -> Unit, onDelete: () -> Unit) {
    val expired = n.show_until?.let { runCatching { LocalDate.parse(it.take(10)).isBefore(LocalDate.now()) }.getOrDefault(false) } == true
    val status = if (!n.is_published) "Draft" else if (expired) "Expired" else "Shown"
    AdminCard(actions = {
        AdminBtn("Edit", enabled = busy == null, onClick = onEdit)
        AdminBtn(if (busy == "delete:${n.notice_id}") "Deleting…" else "Delete", AdminBtnStyle.Danger, enabled = busy == null, onClick = onDelete)
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminTitle(n.title.orEmpty(), modifier = Modifier.weight(1f))
            Badge(status, if (status == "Shown") Tone.Success else Tone.Danger)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (n.is_pinned) Badge("Pinned", Tone.Pending)
            n.version_label?.takeIf { it.isNotBlank() }?.let { AdminChip(it) }
        }
        AdminMeta("Posted", RequestFormat.date(n.created_at))
        AdminMeta("Type", types[n.notice_type] ?: n.notice_type.orEmpty())
        AdminMeta("Audience", mapOf("all" to "Everyone", "requesters" to "Requesters", "osas" to "OSAS")[n.audience] ?: audiences[n.audience] ?: n.audience.orEmpty())
        AdminMeta("Seen by", (n.read_count ?: 0).toString())
    }
}

// ============================== Holidays ==============================

/** .hol-dot colours per holiday type (the calendar's tag colours). */
@Composable
private fun holidayDot(type: String?): Color {
    val dark = MaterialTheme.webColors.isDark
    return when (type) {
        "special" -> if (dark) Color(0xFFF8D38A) else Color(0xFF8A5A0B)
        "closed" -> if (dark) Color(0xFFFFB3AA) else Color(0xFF7A2E2E)
        "regional" -> MaterialTheme.webColors.muted
        else -> if (dark) Color(0xFFFFB3AA) else Color(0xFFA1251A)
    }
}

/**
 * Phase 2f-3c: the website's "Calendar & Holidays" page. Three cards: Holiday source (switch,
 * feed link, last sync, Sync now, Save settings), Add a date, and Holidays in <year> with the year
 * links; each date has its type picker and Show / Hide / Remove.
 */
@Composable
fun HolidaysScreen(vm: SystemAdminViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.loadHolidays() }
    var confirmRemove by rememberSaveable { mutableStateOf<Int?>(null) }
    val h = vm.holidays
    val types = h?.types.labelMap()
    val web = MaterialTheme.webColors

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(
            "Calendar & Holidays", onBack,
            subtitle = "Philippine holidays from Google Calendar, plus OSAS closed dates. They show on every calendar and limit which dates can be booked.",
        )
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize().imePadding(),
        ) {
            vm.message?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearMessages) } }
            vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearMessages) } }
            if (h == null) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { if (vm.loading) CircularProgressIndicator() } }
            } else {
                item(key = "source:${h.enabled}:${h.feed_url}") { HolidaySource(vm, h.enabled == true, h.feed_url.orEmpty(), h.last_sync, h.last_error) }
                item { AddDate(vm, types) }
                item {
                    Group("Holidays in ${vm.holidayYear}", "${h.items.orEmpty().size} date${if (h.items.orEmpty().size == 1) "" else "s"}. Changing the type of a Google holiday keeps your choice when the list is synced again.") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            vm.holidayYears.forEach { y ->
                                val on = y == vm.holidayYear
                                Text(
                                    y.toString(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) web.activeGreen else web.card)
                                        .border(1.dp, if (on) web.activeGreen else web.border, RoundedCornerShape(8.dp))
                                        .clickable(enabled = !on && !vm.loading) { vm.loadHolidays(y) }.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        if (h.items.isNullOrEmpty()) Note("No holidays saved for ${vm.holidayYear} yet. Press Sync now above, or add a date.")
                    }
                }
                items(h.items.orEmpty(), key = { it.holiday_id }) { d ->
                    HolidayRow(d, types, vm.busy, onType = { vm.changeHolidayType(d.holiday_id, it) {} },
                        onRemove = { confirmRemove = d.holiday_id }, onShow = { vm.restoreHoliday(d.holiday_id) })
                }
            }
        }
    }

    confirmRemove?.let { id ->
        val d = h?.items?.firstOrNull { it.holiday_id == id }
        if (d == null) { confirmRemove = null; return@let }
        val verb = if (d.fromFeed) "Hide" else "Remove"
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("$verb ${d.name}?") },
            text = { Text(if (d.fromFeed) "It will be hidden from every calendar and no longer limit bookings. You can show it again later." else "This date will be removed.") },
            confirmButton = { TextButton(onClick = { confirmRemove = null; vm.removeHoliday(id) }) { Text(verb, color = web.danger) } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancel") } },
        )
    }
}

/** The "Holiday source" card. */
@Composable
private fun HolidaySource(vm: SystemAdminViewModel, enabled: Boolean, feedUrl: String, lastSync: String?, lastError: String?) {
    var on by rememberSaveable { mutableStateOf(enabled) }
    var url by rememberSaveable { mutableStateOf(feedUrl) }
    val web = MaterialTheme.webColors
    Group("Holiday source", null) {
        Text(
            buildAnnotatedString {
                append("Booking rule: ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("regular holidays") }
                append(" and ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("OSAS closed dates") }
                append(" can't be booked; ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("special non-working days") }
                append(" can, with a warning on the calendar.")
            },
            fontSize = 13.sp, color = web.muted,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Show Philippine holidays", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = { on = it })
        }
        OutlinedTextField(
            url, { url = it.trim().take(500) }, label = { Text("Google holiday feed (.ics link)") }, singleLine = true,
            supportingText = { Text("Google's public \"Holidays in the Philippines\" calendar. Leave empty to use the default.") },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            lastSync?.let { "Last synced ${RequestFormat.timestamp(it).ifEmpty { it }}" } ?: "Not synced yet",
            fontWeight = FontWeight.Bold, fontSize = 13.sp,
        )
        lastError?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 12.5.sp, color = web.danger) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = vm::syncHolidays, enabled = vm.busy == null && enabled, modifier = Modifier.weight(1f)) {
                Text(if (vm.busy == "sync") "Syncing…" else "Sync now")
            }
            Button(onClick = { vm.saveHolidaySettings(on, url) {} }, enabled = vm.busy == null, modifier = Modifier.weight(1f)) {
                Text(if (vm.busy == "save") "Saving…" else "Save settings")
            }
        }
    }
}

/** The "Add a date" card. */
@Composable
private fun AddDate(vm: SystemAdminViewModel, types: Map<String, String>) {
    var date by rememberSaveable { mutableStateOf("") }
    var range by rememberSaveable { mutableStateOf(false) }
    var end by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("closed") }
    val first = LocalDate.of(vm.holidayYears.first, 1, 1)
    val last = LocalDate.of(vm.holidayYears.last, 12, 31)
    Group("Add a date", "School breaks, campus events, or a holiday Google doesn't have yet (e.g. a new proclamation or Eid'l Fitr / Eid'l Adha).") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().clickable { range = !range }) {
            Switch(checked = range, onCheckedChange = { range = it })
            Text("Date range (several days)", fontSize = 14.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField(if (range) "From" else "Date", date, { date = it }, earliest = first, latest = last, modifier = Modifier.weight(1f))
            if (range) DateField("To", end, { end = it }, earliest = runCatching { LocalDate.parse(date) }.getOrDefault(first), latest = last, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Name") }, placeholder = { Text("e.g. Semestral break") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        DropdownField("Type", types[type] ?: type, types.keys.toList(), { types[it] ?: it }, { type = it }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { vm.addHoliday(date, if (range) end else null, name.trim(), type) { date = ""; end = ""; name = ""; range = false } },
            enabled = vm.busy == null && date.isNotEmpty() && name.isNotBlank() && (!range || end.isNotEmpty()),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (vm.busy == "add") "Adding…" else "Add date") }
    }
}

/** A row of the website's holidays table: Date, Name (Hidden), Type (picker with its dot), Source, Show / Hide / Remove. */
@Composable
private fun HolidayRow(d: AdminHoliday, types: Map<String, String>, busy: String?, onType: (String) -> Unit, onRemove: () -> Unit, onShow: () -> Unit) {
    val date = runCatching { LocalDate.parse(d.holiday_date?.take(10)) }.getOrNull()
    AdminCard(actions = {
        if (d.is_hidden) AdminBtn(if (busy == "restore:${d.holiday_id}") "Showing…" else "Show", AdminBtnStyle.Primary, enabled = busy == null, onClick = onShow)
        else AdminBtn(
            if (busy == "remove:${d.holiday_id}") "Saving…" else if (d.fromFeed) "Hide" else "Remove",
            AdminBtnStyle.Danger, enabled = busy == null, onClick = onRemove,
        )
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                date?.format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", java.util.Locale.US)) ?: d.holiday_date.orEmpty(),
                fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.webColors.muted, modifier = Modifier.weight(1f),
            )
            if (d.is_hidden) Badge("Hidden", Tone.Danger)
        }
        AdminTitle(d.name.orEmpty())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(holidayDot(d.holiday_type)))
            DropdownField(
                "Type", types[d.holiday_type] ?: d.holiday_type.orEmpty(), types.keys.toList(), { types[it] ?: it },
                { if (it != d.holiday_type) onType(it) }, enabled = busy == null, modifier = Modifier.weight(1f),
            )
        }
        AdminMeta("Source", if (d.fromFeed) "Google" else "OSAS")
        if (d.fromFeed && d.type_locked == "1") Note("type set by OSAS")
    }
}

// ============================== Settings ==============================

/** The website's setting groups (views/admin/settings), in its order. Keys not listed go to "Other". */
private val SETTING_GROUPS = listOf(
    Triple("Request rules", "How early organizations must file an activity request, and how far ahead they may schedule one.",
        listOf("lead_time_on_campus_days", "lead_time_off_campus_days", "max_advance_months")),
    Triple("Approvals & wet signatures", "After the online pre-approval, how long requesters have to bring the signed form to OSAS before the request expires.",
        listOf("signature_deadline_days")),
    Triple("QR codes", "How long an approved (wet-signed) activity's QR code stays valid.", listOf("qr_expiration_days")),
    Triple("File uploads", "Size limits for documents and profile pictures.", listOf("document_max_size_mb", "photo_max_size_mb")),
    Triple("Lists & display", "What OSAS staff see by default in list pages.", listOf("staff_list_window_months")),
    Triple("Data retention", "Old login attempts, read notifications, QR scan logs and notifications left in the recycle bin are removed automatically once a day. Requests, documents, approvals and audit logs are never removed.",
        listOf("retention_login_attempts_days", "retention_read_notifications_days", "notification_bin_days", "retention_scan_logs_months")),
    Triple("Sign-in & sessions", "How long people stay signed in. Changes apply to everyone on their next page load.",
        listOf("session_idle_minutes", "session_absolute_hours")),
)

/** The unit beside each field, from the key's ending (as the website works it out). */
private fun unitFor(key: String) = when {
    key.endsWith("_days") -> "days"
    key.endsWith("_months") -> "months"
    key.endsWith("_minutes") -> "minutes"
    key.endsWith("_hours") -> "hours"
    key.endsWith("_mb") -> "MB"
    else -> ""
}

/**
 * Phase 2f-3c: the website's "System Settings" page. Link cards for Activity types, Venues,
 * Calendar & holidays and Notices; Backup & maintenance (downloads stay on the website, clean-up
 * runs here); then every setting group as number fields with one "Save Settings".
 */
@Composable
fun SettingsAdminScreen(
    vm: SystemAdminViewModel,
    onBack: () -> Unit,
    onOpenTypes: () -> Unit,
    onOpenVenues: () -> Unit,
    onOpenHolidays: () -> Unit,
    onOpenNotices: () -> Unit,
) {
    LaunchedEffect(Unit) { vm.clearMessages(); vm.loadSettings(); if (vm.holidays == null) vm.loadHolidays() }
    var confirmCleanup by rememberSaveable { mutableStateOf(false) }
    val s = vm.settings
    val uri = LocalUriHandler.current
    // The values being typed, by key (filled from the server once it answers).
    val values = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(s) { s?.items?.forEach { values[it.setting_key] = it.setting_value.orEmpty() } }
    val byKey = s?.items.orEmpty().associateBy { it.setting_key }
    val grouped = SETTING_GROUPS.flatMap { it.third }.toSet()
    val groups = SETTING_GROUPS + listOfNotNull(
        byKey.keys.filter { it !in grouped }.takeIf { it.isNotEmpty() }?.let { Triple("Other", "Additional system values.", it) },
    )
    val changed = byKey.filter { (k, st) -> values[k] != null && values[k] != st.setting_value.orEmpty() }.keys

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("System Settings", onBack, subtitle = "Configure system-wide rules used throughout ReserveOSAS.")
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize().imePadding(),
        ) {
            vm.message?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearMessages) } }
            vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearMessages) } }
            item {
                Group("Activity types", "The types offered on the request form, which ones are multi-day, and whether each counts as Curricular or Non-Academic in Reports.") {
                    LinkRow("Types shown on the request form", "Manage", onOpenTypes)
                }
            }
            item {
                Group("Venues", "The rooms and places of each campus, with their capacity. Requesters pick from this list (or choose Other), so clashing bookings of the same room are always caught.") {
                    LinkRow("Venues shown on the request form", "Manage", onOpenVenues)
                }
            }
            item {
                val h = vm.holidays
                Group("Calendar & holidays", "Philippine holidays from Google Calendar plus OSAS closed dates. Regular holidays and closed dates can't be booked; special non-working days show a warning.") {
                    LinkRow(
                        if (h?.enabled == false) "Holidays are turned off" else "Holidays are shown on the calendars",
                        "Manage", onOpenHolidays,
                        sub = h?.let { it.last_sync?.let { t -> "Last synced ${RequestFormat.timestamp(t).ifEmpty { t }}." } ?: "Not synced yet." },
                    )
                }
            }
            item {
                Group("Notices & update log", "Post system updates, maintenance windows and office notices. They appear under Notifications > Updates & Notices with an unread count.") {
                    LinkRow("Notices and release notes", "Manage", onOpenNotices)
                }
            }
            item {
                Group("Backup & maintenance", "Download a copy of everything before big changes, and keep it somewhere safe (it contains personal data). Restore the database with phpMyAdmin > Import.") {
                    LinkRow("Database backup (.sql)", "Open website", { uri.openUri(Api.WEB_URL + "admin/settings") }, sub = "All requests, users, logs and settings. Downloads stay on the website.")
                    LinkRow("Uploaded documents (.zip)", "Open website", { uri.openUri(Api.WEB_URL + "admin/settings") }, sub = "The attached PDFs. Keep it with the database backup of the same day.")
                    LinkRow(
                        "Clean up old data now", if (vm.busy == "cleanup") "Running…" else "Run now", { confirmCleanup = true },
                        sub = "Runs the Data retention rules below right away (they also run once a day by themselves).", enabled = vm.busy == null,
                    )
                }
            }
            if (s == null) {
                item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { if (vm.loading) CircularProgressIndicator() } }
            } else {
                groups.forEach { (title, desc, keys) ->
                    val rows = keys.mapNotNull { byKey[it] }
                    if (rows.isNotEmpty()) item(key = "group:$title") {
                        Group(title, desc) {
                            rows.forEach { st -> SettingRow(st, values[st.setting_key].orEmpty()) { values[st.setting_key] = it } }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Note("Changes apply right away to new requests, uploads, QR codes and sign-in rules.")
                        Button(
                            onClick = { vm.saveSettings(changed.associateWith { values[it].orEmpty().trim() }) },
                            enabled = vm.busy == null && changed.isNotEmpty() && changed.all { values[it].orEmpty().isNotBlank() },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (vm.busy == "save") "Saving…" else "Save Settings") }
                    }
                }
            }
        }
    }

    if (confirmCleanup) {
        AlertDialog(
            onDismissRequest = { confirmCleanup = false },
            title = { Text("Clean up old data?") },
            text = { Text("Old login attempts, used reset links, old read notifications, old QR scan logs and expired recycle-bin notifications will be deleted, using the limits under Data retention.") },
            confirmButton = { TextButton(onClick = { confirmCleanup = false; vm.runCleanup() }) { Text("Clean up") } },
            dismissButton = { TextButton(onClick = { confirmCleanup = false }) { Text("Cancel") } },
        )
    }
}

/** One setting: label and description, the number field with its unit. */
@Composable
private fun SettingRow(st: AdminSetting, value: String, onChange: (String) -> Unit) {
    val unit = unitFor(st.setting_key)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        Text(st.label ?: st.setting_key, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        st.description?.takeIf { it.isNotBlank() }?.let { Note(it) }
        OutlinedTextField(
            value, { v -> onChange(v.filter { it.isDigit() }.take(7)) }, singleLine = true,
            suffix = { if (unit.isNotEmpty()) Text(unit) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A settings row with a button on the right (.settings-row). */
@Composable
private fun LinkRow(label: String, button: String, onClick: () -> Unit, sub: String? = null, enabled: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            sub?.let { Note(it) }
        }
        AdminBtn(button, enabled = enabled, onClick = onClick)
    }
}

/** .settings-group: a card with a title, a muted description and its rows. */
@Composable
private fun Group(title: String, desc: String?, content: @Composable ColumnScope.() -> Unit) {
    AdminCard {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        desc?.let { Note(it) }
        content()
    }
}

/** .act-muted */
@Composable
private fun Note(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.webColors.muted)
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
