@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.ucc.reserveosas.ui.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.model.BinItem
import com.ucc.reserveosas.model.NoticeItem
import com.ucc.reserveosas.model.NotificationItem
import com.ucc.reserveosas.notifications.NotificationFormat
import com.ucc.reserveosas.notifications.NotificationsViewModel
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.PageTabs
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.Tone
import com.ucc.reserveosas.ui.theme.webColors

/**
 * Phase 2e: the website's Notifications page (views/notifications/index.php) on a phone: one page
 * with three tabs, Notifications | Updates & Notices | Recycle bin. [startTab]: 0, 1 or 2.
 */
@Composable
fun NotificationsScreen(
    vm: NotificationsViewModel,
    startTab: Int,
    onBack: () -> Unit,
    onOpenRequest: (ref: String) -> Unit,
) {
    var tab by rememberSaveable(startTab) { mutableStateOf(startTab) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(tab) {
        when (tab) {
            0 -> { vm.leaveBin(); vm.reload() }
            1 -> vm.loadNotices()
            2 -> vm.openBin()
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Notifications", onBack, subtitle = "Updates on your requests, schedules, and account.")
        PageTabs(
            tabs = listOf(
                "Notifications" to vm.unread?.takeIf { it > 0 },
                "Updates & Notices" to vm.unreadNotices?.takeIf { it > 0 },
                "Recycle bin" to vm.inBin?.takeIf { it > 0 },
            ),
            selected = tab,
            onSelect = { tab = it },
            scrollable = true,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
        vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
        when (tab) {
            0 -> NotificationsTab(vm, onOpenRequest, onConfirm = { confirm = it })
            1 -> NoticesTab(vm)
            else -> BinTab(vm, onConfirm = { confirm = it })
        }
    }

    // The website's confirmation texts.
    confirm?.let { c ->
        val (title, text, ok) = when {
            c == "clear" -> Triple("Clear all notifications?", "They move to the recycle bin, where you can restore them for ${vm.binDays} days.", "Clear all")
            c == "empty" -> Triple("Empty the recycle bin?", "Every notification in the recycle bin will be deleted permanently. This cannot be undone.", "Empty bin")
            c.startsWith("delete:") -> Triple("Delete this notification?", "It moves to the recycle bin, where you can restore it for ${vm.binDays} days.", "Delete")
            else -> Triple("Delete forever?", "It will be deleted permanently. This cannot be undone.", "Delete forever")
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    when {
                        c == "clear" -> vm.deleteAll()
                        c == "empty" -> vm.emptyBin()
                        c.startsWith("delete:") -> vm.items.firstOrNull { it.id.toString() == c.removePrefix("delete:") }?.let(vm::delete)
                        c.startsWith("purge:") -> vm.binItems.firstOrNull { it.id.toString() == c.removePrefix("purge:") }?.let(vm::purge)
                    }
                }) { Text(ok, color = MaterialTheme.webColors.danger) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------- Notifications tab

private val CATEGORIES = listOf("requests" to "Requests", "reschedules" to "Reschedules", "system" to "System")

/** NotificationPresenter::category(): from the title. */
private fun category(title: String?): String {
    val t = title.orEmpty().lowercase()
    return when {
        "reschedul" in t -> "reschedules"
        "request" in t -> "requests"
        else -> "system"
    }
}

@Composable
private fun NotificationsTab(vm: NotificationsViewModel, onOpenRequest: (String) -> Unit, onConfirm: (String) -> Unit) {
    // All / Unread and the type chips filter on the phone only, like the website.
    var onlyUnread by rememberSaveable { mutableStateOf(false) }
    var cat by rememberSaveable { mutableStateOf("") }
    val busy = vm.busy != null
    val shown = vm.items.filter { (!onlyUnread || !it.is_read) && (cat == "" || category(it.title) == cat) }

    PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.reload(pull = true) }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // .notif-toolbar
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                    PillButton(if (vm.busy == "read-all") "Marking…" else "Mark all as read", enabled = !busy && (vm.unread ?: 0) > 0, onClick = vm::markAllRead)
                    PillButton("Clear all", danger = true, enabled = !busy && vm.items.isNotEmpty()) { onConfirm("clear") }
                }
            }
            if (vm.items.isNotEmpty()) {
                // .notif-filters: All / Unread, then the type chips.
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        FilterTab("All", vm.items.size, !onlyUnread) { onlyUnread = false }
                        FilterTab("Unread", vm.unread ?: vm.items.count { !it.is_read }, onlyUnread) { onlyUnread = true }
                    }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("All types", cat == "") { cat = "" }
                        CATEGORIES.forEach { (k, label) -> Chip(label, cat == k) { cat = k } }
                    }
                }
            }
            when {
                vm.loading && vm.items.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.listError != null && vm.items.isEmpty() -> item { Empty("Couldn't load your notifications", vm.listError!!, retry = { vm.reload() }) }
                vm.items.isEmpty() -> item { Empty("You're all caught up", "You have no notifications yet. Updates about your requests will show up here.") }
                shown.isEmpty() -> item {
                    Empty(
                        if (onlyUnread) "No unread notifications" else "Nothing in this category",
                        if (onlyUnread) "You've read everything. Nice." else "Try another type.",
                    )
                }
                else -> {
                    shown.groupBy { NotificationFormat.group(it.created_at) }.forEach { (label, list) ->
                        item(key = "h:$label") {
                            Text(
                                label.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.26.sp,
                                color = MaterialTheme.webColors.muted, modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                        items(list, key = { it.id }) { n ->
                            NotificationCard(
                                n,
                                deleting = vm.busy == "delete:${n.id}",
                                enabled = !busy,
                                onMarkRead = { vm.markRead(n) },
                                onView = NotificationFormat.referenceCode(n.title, n.message)?.let { ref ->
                                    { vm.markRead(n); onOpenRequest(ref) }
                                },
                                onDelete = { onConfirm("delete:${n.id}") },
                            )
                        }
                    }
                    loadMore(vm.listError, vm.hasMore, vm.items.size, vm::loadMore)
                }
            }
        }
    }
}

private fun LazyListScope.loadMore(error: String?, hasMore: Boolean, size: Int, load: () -> Unit) {
    item {
        when {
            error != null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextButton(onClick = load) { Text("Try again") } }
            hasMore -> {
                LaunchedEffect(size) { load() }
                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

/** --tone colours of .notif-dot and the "New" pill. */
private fun toneColor(t: Tone): Color = when (t) {
    Tone.Success -> Color(0xFF2F9E62)
    Tone.Danger -> Color(0xFFD64C4C)
    else -> Color(0xFF3F6FD8)
}

/**
 * .notif-card: tone dot, bold title with a "New" pill, the message, "Type · when", and the links
 * (View request, Dismiss); × deletes. Unread cards get a tinted border and a coloured bar on the left.
 */
@Composable
private fun NotificationCard(
    n: NotificationItem,
    deleting: Boolean,
    enabled: Boolean,
    onMarkRead: () -> Unit,
    onView: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val web = MaterialTheme.webColors
    val tone = NotificationFormat.tone(n.title)
    val c = toneColor(tone)
    val unread = !n.is_read
    Surface(
        color = web.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (unread) c.copy(alpha = 0.35f) else web.border),
        modifier = Modifier.fillMaxWidth()
            .then(if (unread) Modifier.clickable(enabled = enabled, onClick = onMarkRead) else Modifier)
            .drawBehind {
                if (unread) drawRoundRect(c, topLeft = Offset(0f, 16.dp.toPx()), size = Size(3.dp.toPx(), size.height - 32.dp.toPx()), cornerRadius = CornerRadius(3.dp.toPx()))
            },
    ) {
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 14.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneDot(tone)
            Column(Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(n.title ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    if (unread) {
                        Text(
                            "NEW", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.33.sp, color = c,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(n.message ?: "", fontSize = 14.5.sp, lineHeight = 21.sp, color = web.muted, modifier = Modifier.padding(top = 6.dp))
                Text(
                    "${CATEGORIES.first { it.first == category(n.title) }.second} · ${NotificationFormat.whenText(n.created_at)}",
                    fontSize = 12.5.sp, color = web.muted, modifier = Modifier.padding(top = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(top = 10.dp)) {
                    if (onView != null) LinkText("View request", primary = true, enabled = enabled, onClick = onView)
                    LinkText(if (deleting) "Deleting…" else "Dismiss", enabled = enabled, onClick = onDelete)
                }
            }
            IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.size(32.dp)) {
                Icon(AppIcons.Close, "Delete notification", tint = web.muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ToneDot(tone: Tone) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 1.dp).size(22.dp).clip(CircleShape).background(toneColor(tone))) {
        Text(
            when (tone) { Tone.Success -> "✓"; Tone.Danger -> "✕"; else -> "i" },
            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        )
    }
}

// ---------------------------------------------------------------- Updates & Notices tab

@Composable
private fun NoticesTab(vm: NotificationsViewModel) {
    PullToRefreshBox(isRefreshing = vm.noticesLoading && vm.notices.isNotEmpty(), onRefresh = vm::loadNotices, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                vm.noticesLoading && vm.notices.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.noticesError != null && vm.notices.isEmpty() -> item { Empty("Couldn't load the updates", vm.noticesError!!, retry = vm::loadNotices) }
                vm.notices.isEmpty() -> item { Empty("No updates yet", "System updates, maintenance schedules and OSAS notices will show up here.") }
                else -> items(vm.notices, key = { it.id }) { NoticeCard(it) }
            }
        }
    }
}

/** .notice-card: type and version pills, Pinned / New, title, the body, date and who posted it. */
@Composable
private fun NoticeCard(n: NoticeItem) {
    val web = MaterialTheme.webColors
    Surface(
        color = web.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (n.is_new) web.activeGreen.copy(alpha = 0.35f) else web.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val (bg, fg) = when (n.type) {
                    "maintenance" -> Color(0xFFFEF3C7) to Color(0xFF92400E)
                    "notice" -> Color(0xFFDBEAFE) to Color(0xFF1E40AF)
                    else -> web.activeLight to web.activeText
                }
                SmallPill(n.type_label ?: "Notice", bg, fg)
                n.version_label?.takeIf { it.isNotBlank() }?.let { SmallPill(it, web.activeLight, web.activeText) }
                if (n.is_pinned) SmallPill("PINNED", Color(0xFFE5E7EB), Color(0xFF374151))
                if (n.is_new) SmallPill("NEW", Color(0x1F3F6FD8), Color(0xFF3F6FD8))
            }
            Text(n.title ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            Text(n.body ?: "", fontSize = 14.5.sp, lineHeight = 21.sp, color = web.muted, modifier = Modifier.padding(top = 8.dp))
            Text(
                listOfNotNull(RequestFormat.date(n.created_at), n.posted_by?.let { "Posted by $it" }).joinToString(" · "),
                fontSize = 12.5.sp, color = web.muted, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

// ---------------------------------------------------------------- Recycle bin tab

@Composable
private fun BinTab(vm: NotificationsViewModel, onConfirm: (String) -> Unit) {
    val busy = vm.busy != null
    PullToRefreshBox(isRefreshing = vm.binLoading && vm.binItems.isNotEmpty(), onRefresh = vm::reloadBin, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Deleted notifications stay here for ${vm.binDays} days, then they are removed for good.",
                        fontSize = 14.5.sp, color = MaterialTheme.webColors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                        PillButton(if (vm.busy == "restore-all") "Restoring…" else "Restore all", enabled = !busy && vm.binItems.isNotEmpty(), onClick = vm::restoreAll)
                        PillButton("Empty bin", danger = true, enabled = !busy && vm.binItems.isNotEmpty()) { onConfirm("empty") }
                    }
                }
            }
            when {
                vm.binLoading && vm.binItems.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.binError != null && vm.binItems.isEmpty() -> item { Empty("Couldn't load the recycle bin", vm.binError!!, retry = vm::reloadBin) }
                vm.binItems.isEmpty() -> item { Empty("The recycle bin is empty", "Notifications you delete will stay here for ${vm.binDays} days.") }
                else -> {
                    items(vm.binItems, key = { it.id }) { b -> BinCard(b, vm, enabled = !busy, onPurge = { onConfirm("purge:${b.id}") }) }
                    loadMore(vm.binError, vm.binHasMore, vm.binItems.size, vm::loadMoreBin)
                }
            }
        }
    }
}

@Composable
private fun BinCard(b: BinItem, vm: NotificationsViewModel, enabled: Boolean, onPurge: () -> Unit) {
    val web = MaterialTheme.webColors
    val tone = NotificationFormat.tone(b.title)
    val days = b.days_left ?: 0
    Surface(color = web.card, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, web.border), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneDot(tone)
            Column(Modifier.weight(1f)) {
                Text(b.title ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(b.message ?: "", fontSize = 14.5.sp, lineHeight = 21.sp, color = web.muted, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 8.dp)) {
                    Text("Deleted ${RequestFormat.timestamp(b.deleted_at)} · ", fontSize = 12.5.sp, color = web.muted)
                    Text(
                        if (days > 0) "$days day${if (days == 1) "" else "s"} left" else "Removed at the next clean-up",
                        fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                        color = if (days <= 3) web.danger else web.muted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(top = 10.dp)) {
                    LinkText(if (vm.busy == "restore:${b.id}") "Restoring…" else "Restore", primary = true, enabled = enabled) { vm.restore(b) }
                    LinkText(if (vm.busy == "purge:${b.id}") "Deleting…" else "Delete forever", enabled = enabled, onClick = onPurge)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- small pieces

/** .notif-btn: a pill with a green (or red) border. */
@Composable
private fun PillButton(text: String, danger: Boolean = false, enabled: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    val c = if (danger) web.danger else web.activeText
    Text(
        text,
        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        color = if (enabled) c else web.muted,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, if (enabled) c else web.border, RoundedCornerShape(50))
            .background(web.card)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

/** .notif-tab: "All 12" / "Unread 3", underlined when picked. */
@Composable
private fun FilterTab(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected) MaterialTheme.colorScheme.onSurface else web.muted)
            Text(
                count.toString(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = web.muted,
                modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, web.border, RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 1.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(if (selected) web.activeGreen else Color.Transparent))
    }
}

/** .notif-chip */
@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Text(
        label,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = if (selected) web.activeText else web.muted,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) web.activeLight else web.card)
            .border(1.dp, if (selected) web.activeGreen else web.border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 5.dp),
    )
}

@Composable
private fun SmallPill(text: String, bg: Color, fg: Color) {
    Text(
        text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** .notif-link */
@Composable
private fun LinkText(text: String, primary: Boolean = false, enabled: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Text(
        text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        color = if (primary) web.activeText else web.muted,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(vertical = 2.dp),
    )
}

/** .notif-empty: dashed box, a round green icon, a title and a line. */
@Composable
private fun Empty(title: String, text: String, retry: (() -> Unit)? = null) {
    val web = MaterialTheme.webColors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRoundRect(
                    web.border,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    ),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                )
            }
            .padding(horizontal = 20.dp, vertical = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp).clip(CircleShape).background(web.activeLight)) {
            Icon(AppIcons.Bell, null, tint = web.activeText, modifier = Modifier.size(26.dp))
        }
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        Text(text, fontSize = 14.sp, color = web.muted, textAlign = TextAlign.Center)
        if (retry != null) TextButton(onClick = retry) { Text("Try again") }
    }
}
