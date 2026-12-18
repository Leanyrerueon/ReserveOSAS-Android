package com.ucc.reserveosas.ui.reschedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.Schedule
import com.ucc.reserveosas.reschedule.RescheduleViewModel
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.DateField
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.components.TimeField
import com.ucc.reserveosas.ui.requests.RequestFormat
import java.time.LocalDate

private fun schedule(date: String?, endDate: String?, start: String?, end: String?): String =
    listOf(RequestFormat.dateRange(date, endDate), RequestFormat.timeRange(start, end)).filter { it.isNotEmpty() }.joinToString(" · ")

private fun schedule(s: Schedule?): String = schedule(s?.date, s?.end_date, s?.start_time, s?.end_time)

/** Home > Reschedules: requests waiting for OSAS (withdraw) and the activities that can be moved. */
@Composable
fun ReschedulesScreen(vm: RescheduleViewModel, onBack: () -> Unit, onReschedule: (Int) -> Unit, onOpenRequest: (Int) -> Unit) {
    LaunchedEffect(Unit) { vm.load() }
    var confirmWithdraw by rememberSaveable { mutableStateOf<Int?>(null) }
    val o = vm.overview

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Reschedules", onBack)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                vm.listError?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
                vm.listMessage?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }
                when {
                    o == null && vm.loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    o == null -> OutlinedButton(onClick = vm::load, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                    else -> {
                        val pending = o.pending.orEmpty()
                        Section("Waiting for OSAS (${pending.size})") {
                            if (pending.isEmpty()) Small("No reschedule requests are waiting.")
                            pending.forEach { p ->
                                Text(p.title ?: "", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Small("${p.reference_code ?: ""} · ${p.venue ?: ""}")
                                Small("Now: ${schedule(p.current)}")
                                Text("Requested: ${schedule(p.requested)}", style = MaterialTheme.typography.bodyMedium)
                                Small(listOfNotNull(p.reason, p.reason_details?.takeIf { it.isNotBlank() }).joinToString(": "))
                                Row2(
                                    { TextButton(onClick = { onOpenRequest(p.request_id) }) { Text("View request") } },
                                    {
                                        TextButton(onClick = { confirmWithdraw = p.id }, enabled = vm.withdrawingId == null) {
                                            Text(if (vm.withdrawingId == p.id) "Withdrawing…" else "Withdraw")
                                        }
                                    },
                                )
                            }
                        }
                        val eligible = o.eligible.orEmpty()
                        Section("Can be rescheduled (${eligible.size})") {
                            Small(
                                "Approved activities can be moved once (${o.max_reschedules ?: 1} per activity), " +
                                    "up to 7 days after they end. OSAS reviews each new schedule."
                            )
                            if (eligible.isEmpty()) Small("None right now.")
                            eligible.forEach { a ->
                                Text(a.title ?: "", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Small("${a.reference_code ?: ""} · ${a.venue ?: ""}")
                                Small(schedule(a.activity_date, a.end_date, a.start_time, a.end_time))
                                OutlinedButton(onClick = { onReschedule(a.request_id) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Request a new schedule")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmWithdraw?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmWithdraw = null },
            title = { Text("Withdraw the reschedule request?") },
            text = { Text("The activity keeps its current schedule.") },
            confirmButton = { TextButton(onClick = { confirmWithdraw = null; vm.withdraw(id) }) { Text("Withdraw") } },
            dismissButton = { TextButton(onClick = { confirmWithdraw = null }) { Text("Keep it") } },
        )
    }
}

/** The Reschedule form for one approved activity (POST reschedules). */
@Composable
fun RescheduleFormScreen(vm: RescheduleViewModel, requestId: Int, onBack: () -> Unit, onDone: (Int) -> Unit) {
    LaunchedEffect(requestId) { vm.openForm(requestId) }
    val a = vm.activity
    val enabled = !vm.submitting

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        ScreenHeader("Reschedule", onBack)
        when {
            a == null && (vm.loading || vm.overview == null) -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (vm.listError != null) Text(vm.listError!!, textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp))
                else CircularProgressIndicator()
            }
            a == null -> Text(
                "This activity can't be rescheduled right now: it may already have a pending or past reschedule, " +
                    "or it ended more than 7 days ago.",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            else -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
                ) {
                    Section(a.title ?: "Activity") {
                        Small("${a.reference_code ?: ""} · ${a.venue ?: ""}")
                        Text("Current schedule: ${schedule(a.activity_date, a.end_date, a.start_time, a.end_time)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Section("New schedule") {
                        val today = LocalDate.now()
                        val latest = today.plusMonths(12)
                        DateField(
                            label = if (a.is_multi_day) "New start date" else "New date",
                            value = vm.newDate, onChange = { vm.newDate = it },
                            earliest = today, latest = latest, enabled = enabled,
                            supportingText = "OSAS checks holidays, closed dates and venue bookings.",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (a.is_multi_day) {
                            DateField(
                                label = "New end date",
                                value = vm.newEndDate, onChange = { vm.newEndDate = it },
                                earliest = runCatching { LocalDate.parse(vm.newDate) }.getOrNull() ?: today,
                                latest = latest, enabled = enabled,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TimeField("Start time", vm.startTime, { vm.startTime = it }, enabled = enabled, modifier = Modifier.fillMaxWidth())
                        TimeField("End time", vm.endTime, { vm.endTime = it }, enabled = enabled, modifier = Modifier.fillMaxWidth())
                    }
                    Section("Reason") {
                        DropdownField(
                            label = "Reason",
                            selectedText = vm.reason,
                            items = vm.reasons,
                            itemText = { it },
                            onSelect = { vm.reason = it },
                            placeholder = "Choose a reason",
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = vm.details,
                            onValueChange = { vm.details = it.take(vm.detailsMax) },
                            label = { Text(if (vm.reason == vm.otherReason) "Describe the reason" else "Details (optional)") },
                            enabled = enabled,
                            minLines = 3,
                            supportingText = { Text("${vm.details.length}/${vm.detailsMax}") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    vm.formError?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
                    BusyButton(
                        text = if (vm.submitting) "Sending…" else "Send reschedule request",
                        busy = vm.submitting,
                        onClick = { vm.submit(onDone) },
                    )
                    Small("The activity keeps its current schedule until OSAS approves the new one.")
                }
            }
        }
    }
}

@Composable
private fun Row2(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        first()
        second()
    }
}

@Composable
private fun Small(text: String) {
    if (text.isBlank()) return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
