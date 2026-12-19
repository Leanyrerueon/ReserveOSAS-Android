package com.ucc.reserveosas.ui.review

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.BulkItem
import com.ucc.reserveosas.review.ReviewViewModel
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.DateField
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.StatusBadge
import java.time.LocalDate

/**
 * Screen 7b: cancel every activity in a date range at once (for example a typhoon or a government
 * order). Preview, untick any to keep, then give a category and reason. Up to 200 at a time.
 */
@Composable
fun BulkCancelScreen(vm: ReviewViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.openBulk() }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val campuses = vm.options?.campuses.orEmpty()
    val today = LocalDate.now()
    val busy = vm.bulkLoading || vm.bulkCancelling

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Bulk Cancel", onBack)
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Text(
                    "Cancels several activities at once, for example after a class suspension. Each requester is notified " +
                        "(in the app and by email) and the venues are freed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (campuses.isNotEmpty()) {
                item {
                    DropdownField(
                        label = "Campus",
                        selectedText = campuses.firstOrNull { it.id == vm.campusId }?.name ?: "All campuses",
                        items = listOf<Int?>(null) + campuses.map { it.id },
                        itemText = { id -> campuses.firstOrNull { it.id == id }?.name ?: "All campuses" },
                        onSelect = { vm.selectCampus(it); vm.loadBulk() },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(
                        label = "From", value = vm.bulkFrom,
                        onChange = { vm.setBulkRange(it, vm.bulkTo) },
                        earliest = today, latest = today.plusMonths(12), enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                    DateField(
                        label = "To", value = vm.bulkTo,
                        onChange = { vm.setBulkRange(vm.bulkFrom, it) },
                        earliest = runCatching { LocalDate.parse(vm.bulkFrom) }.getOrDefault(today),
                        latest = today.plusMonths(12), enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            vm.bulkError?.let { item { MessageBox(it, isError = true, onDismiss = vm::clearBulkMessages) } }
            vm.bulkMessage?.let { msg ->
                item {
                    val skipped = vm.bulkSkipped
                    MessageBox(
                        msg + if (skipped.isEmpty()) "" else "\nNot cancelled (changed meanwhile): " +
                            skipped.joinToString("; ") { "${it.reference_code ?: ""} ${it.title ?: ""} (${it.reason ?: ""})" },
                        isError = false,
                        onDismiss = vm::clearBulkMessages,
                    )
                }
            }
            when {
                vm.bulkLoading && vm.bulkItems.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                vm.bulkItems.isEmpty() -> item {
                    Text(
                        "No active activities fall in this range.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
                else -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${vm.bulkSelected.size} of ${vm.bulkItems.size} selected" +
                                    if (vm.bulkTruncated) " (only the first 200 are shown)" else "",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            val all = vm.bulkSelected.size == vm.bulkItems.size
                            TextButton(onClick = { vm.selectAllBulk(!all) }, enabled = !busy) { Text(if (all) "Select none" else "Select all") }
                        }
                    }
                    items(vm.bulkItems, key = { it.id }) { b -> BulkRow(b, b.id in vm.bulkSelected, !busy) { vm.toggleBulk(b.id) } }
                    item {
                        BusyButton(
                            text = if (vm.bulkCancelling) "Cancelling…" else "Cancel selected activities (${vm.bulkSelected.size})",
                            busy = vm.bulkCancelling,
                            enabled = !busy && vm.bulkSelected.isNotEmpty() && vm.options != null,
                            onClick = { confirm = true },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }

    if (confirm) {
        CancelActivityDialog(
            categories = vm.options?.cancel_categories.orEmpty(),
            onConfirm = { category, reason -> confirm = false; vm.bulkCancel(category, reason) },
            onDismiss = { confirm = false },
            title = "Cancel ${vm.bulkSelected.size} ${if (vm.bulkSelected.size == 1) "activity" else "activities"}?",
            text = "Each requester is notified by email, and each QR code will show \"Not Authorized\". This cannot be undone.",
            confirmLabel = "Yes, cancel them",
        )
    }
}

@Composable
private fun BulkRow(b: BulkItem, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onToggle),
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled)
        Column(Modifier.weight(1f)) {
            Text(b.title ?: "", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                listOfNotNull(b.reference_code, RequestFormat.dateRange(b.activity_date, b.end_date), b.submitted_by_name).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusBadge(b.status, b.status_label)
    }
}
