@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.BinItem
import com.ucc.reserveosas.model.NoticeItem
import com.ucc.reserveosas.model.NotificationItem
import com.ucc.reserveosas.notifications.NotificationFormat
import com.ucc.reserveosas.notifications.NotificationsViewModel
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.Tone

/**
 * Notifications: grouped by day like the website. Tapping one marks it read and, when it names a
 * request ("2026-0001"), opens that request through [onOpenRequest] (reference code).
 */
@Composable
fun NotificationsScreen(
    vm: NotificationsViewModel,
    onBack: () -> Unit,
    onOpenBin: () -> Unit,
    onOpenRequest: (ref: String) -> Unit,
) {
    LaunchedEffect(Unit) { vm.reload() }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = vm.busy != null

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Notifications", onBack)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        ) {
            TextButton(onClick = vm::markAllRead, enabled = !busy && (vm.unread ?: 0) > 0) {
                Text(if (vm.busy == "read-all") "Marking…" else "Mark all as read")
            }
            TextButton(onClick = { confirm = "clear" }, enabled = !busy && vm.items.isNotEmpty()) { Text("Clear all") }
            TextButton(onClick = onOpenBin) {
                Text("Recycle bin" + (vm.inBin?.takeIf { it > 0 }?.let { " ($it)" } ?: ""))
            }
        }
        vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages, modifier = Modifier.padding(horizontal = 16.dp)) }
        vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages, modifier = Modifier.padding(horizontal = 16.dp)) }

        PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.reload(pull = true) }, modifier = Modifier.fillMaxSize()) {
            when {
                vm.loading && vm.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                vm.items.isEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyMessage(vm.listError ?: "No notifications. Updates on your requests will appear here.", vm.listError != null) { vm.reload() }
                }
                else -> {
                    val groups = vm.items.groupBy { NotificationFormat.group(it.created_at) }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        groups.forEach { (label, list) ->
                            item(key = "h:$label") {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                            items(list, key = { it.id }) { n ->
                                NotificationCard(n, deleting = vm.busy == "delete:${n.id}", enabled = !busy,
                                    onOpen = {
                                        vm.markRead(n)
                                        NotificationFormat.referenceCode(n.title, n.message)?.let(onOpenRequest)
                                    },
                                    onDelete = { vm.delete(n) },
                                )
                            }
                        }
                        item {
                            when {
                                vm.listError != null -> EmptyMessage(vm.listError!!, true) { vm.loadMore() }
                                vm.hasMore -> {
                                    LaunchedEffect(vm.items.size) { vm.loadMore() }
                                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirm == "clear") {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Clear all notifications?") },
            text = { Text("They move to the recycle bin, where you can restore them for a while.") },
            confirmButton = { TextButton(onClick = { confirm = null; vm.deleteAll() }) { Text("Clear all") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NotificationCard(n: NotificationItem, deleting: Boolean, enabled: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    val tone = NotificationFormat.tone(n.title)
    val ref = NotificationFormat.referenceCode(n.title, n.message)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (n.is_read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp, end = 4.dp)) {
            Box(Modifier.padding(top = 6.dp).size(10.dp).background(tone.text, CircleShape))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        n.title ?: "",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (n.is_read) FontWeight.Normal else FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        NotificationFormat.whenText(n.created_at),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp),
                    )
                }
                Text(n.message ?: "", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ref != null) {
                        Text("View request $ref ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f))
                    } else {
                        Box(Modifier.weight(1f))
                    }
                    if (deleting) {
                        CircularProgressIndicator(Modifier.size(18.dp).padding(end = 12.dp), strokeWidth = 2.dp)
                    } else {
                        TextButton(onClick = onDelete, enabled = enabled) { Text("Delete") }
                    }
                }
            }
        }
    }
}

/** The recycle bin: deleted notifications kept for a number of days, then removed automatically. */
@Composable
fun NotificationBinScreen(vm: NotificationsViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.openBin() }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = vm.busy != null
    val leave = { vm.leaveBin(); onBack() }
    BackHandler(onBack = leave)   // System back too: a restored notification must show in the list.

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Recycle bin", leave)
        Text(
            "Deleted notifications stay here for ${vm.binDays} days, then they're removed for good.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(Modifier.padding(horizontal = 8.dp)) {
            TextButton(onClick = vm::restoreAll, enabled = !busy && vm.binItems.isNotEmpty()) {
                Text(if (vm.busy == "restore-all") "Restoring…" else "Restore all")
            }
            TextButton(onClick = { confirm = "empty" }, enabled = !busy && vm.binItems.isNotEmpty()) {
                Text("Empty recycle bin", color = MaterialTheme.colorScheme.error)
            }
        }
        vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages, modifier = Modifier.padding(horizontal = 16.dp)) }
        vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages, modifier = Modifier.padding(horizontal = 16.dp)) }
        when {
            vm.binLoading && vm.binItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            vm.binItems.isEmpty() -> EmptyMessage(vm.binError ?: "The recycle bin is empty.", vm.binError != null) { vm.reloadBin() }
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(vm.binItems, key = { it.id }) { b -> BinCard(b, vm, busy) { confirm = "purge:${b.id}" } }
                if (vm.binHasMore) {
                    item {
                        LaunchedEffect(vm.binItems.size) { vm.loadMoreBin() }
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }

    when (val c = confirm) {
        "empty" -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Empty the recycle bin?") },
            text = { Text("Everything in it is deleted for good. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirm = null; vm.emptyBin() }) { Text("Empty") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        null -> {}
        else -> {
            val item = vm.binItems.firstOrNull { "purge:${it.id}" == c }
            if (item != null) {
                AlertDialog(
                    onDismissRequest = { confirm = null },
                    title = { Text("Delete for good?") },
                    text = { Text("“${item.title ?: "This notification"}” is deleted permanently.") },
                    confirmButton = { TextButton(onClick = { confirm = null; vm.purge(item) }) { Text("Delete") } },
                    dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
                )
            }
        }
    }
}

@Composable
private fun BinCard(b: BinItem, vm: NotificationsViewModel, busy: Boolean, onPurge: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
            Text(b.title ?: "", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(b.message ?: "", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Received ${NotificationFormat.whenText(b.created_at)} · " +
                    (b.days_left?.let { if (it <= 1) "removed within a day" else "removed in $it days" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row {
                TextButton(onClick = { vm.restore(b) }, enabled = !busy) {
                    Text(if (vm.busy == "restore:${b.id}") "Restoring…" else "Restore")
                }
                TextButton(onClick = onPurge, enabled = !busy) {
                    Text(if (vm.busy == "purge:${b.id}") "Deleting…" else "Delete for good", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** Updates & Notices: system updates, maintenance and notices from OSAS for this role, pinned first. */
@Composable
fun NoticesScreen(vm: NotificationsViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.loadNotices() }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Updates & notices", onBack)
        PullToRefreshBox(isRefreshing = vm.noticesLoading && vm.notices.isNotEmpty(), onRefresh = vm::loadNotices, modifier = Modifier.fillMaxSize()) {
            when {
                vm.noticesLoading && vm.notices.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                vm.notices.isEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyMessage(vm.noticesError ?: "No updates or notices right now.", vm.noticesError != null) { vm.loadNotices() }
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(vm.notices, key = { it.id }) { NoticeCard(it) }
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(n: NoticeItem) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (n.is_pinned) Badge("Pinned", Tone.Pending)
                Badge(n.type_label ?: n.type ?: "Notice", if (n.type == "maintenance") Tone.Danger else Tone.Info)
                n.version_label?.takeIf { it.isNotBlank() }?.let { Badge(it, Tone.Success) }
                if (n.is_new) Badge("New", Tone.Success)
            }
            Text(n.title ?: "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(n.body ?: "", style = MaterialTheme.typography.bodyMedium)
            Text(
                listOfNotNull(n.posted_by, RequestFormat.timestamp(n.created_at).ifEmpty { null }).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyMessage(text: String, isError: Boolean, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(32.dp),
    ) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isError) OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}
