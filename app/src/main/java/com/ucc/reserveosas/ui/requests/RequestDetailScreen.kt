@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.requests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.model.RequestDetail
import com.ucc.reserveosas.model.RequestDocument
import com.ucc.reserveosas.requests.DocumentFiles
import com.ucc.reserveosas.requests.RequestsViewModel
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.RemoteImage
import com.ucc.reserveosas.ui.components.ScreenHeader

/** Screen 2b: one request (GET requests/show), its documents, QR code, history, and endorsing. */
@Composable
fun RequestDetailScreen(vm: RequestsViewModel, id: Int, onBack: () -> Unit) {
    LaunchedEffect(id) { vm.openDetail(id) }
    val d = vm.detail?.takeIf { it.id == id }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Request details", onBack)
        PullToRefreshBox(
            isRefreshing = vm.detailRefreshing,
            onRefresh = vm::reloadDetail,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                ) {
                    when {
                        d != null -> DetailContent(vm, d)
                        vm.detailError != null -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                        ) {
                            Text(vm.detailError!!, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = vm::reloadDetail) { Text("Try again") }
                        }
                        else -> Box(Modifier.fillMaxWidth().padding(top = 64.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailContent(vm: RequestsViewModel, d: RequestDetail) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val p = d.permissions

    // Title block
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                d.reference_code ?: "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            StatusBadge(d.status, d.status_label)
        }
        Text(d.title ?: "(no title)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            d.type?.let { Badge(it, Tone.Info) }
            if (d.is_off_campus == true) Badge("Off-campus", Tone.Pending)
            if (d.has_pending_reschedule == true) Badge("Reschedule pending", Tone.Pending)
        }
    }

    vm.actionError?.let { MessageBox(it, isError = true, onDismiss = vm::clearActionMessages) }
    vm.actionMessage?.let { MessageBox(it, isError = false, onDismiss = vm::clearActionMessages) }

    if (d.status == "pre_approved") {
        val due = d.signature_due_date?.let { " Upload the signed form by ${RequestFormat.date(it)}." } ?: ""
        MessageBox(RequestFormat.SIGNATURE_NOTE + due, isError = false)
    }

    if (p?.endorse == true) EndorseCard(vm)

    Section("Schedule") {
        Field("Date", RequestFormat.dateRange(d.activity_date, d.end_date))
        Field("Time", RequestFormat.timeRange(d.start_time, d.end_time))
        Field("Venue", d.venue)
        Field("Campus", d.campus_name)
        Field("Expected participants", d.expected_participants?.toString())
    }

    Section("Organizer") {
        Field("Organization", d.organization)
        Field("Adviser", d.adviser_name ?: d.adviser_account?.full_name)
        if (d.adviser_account != null) {
            val e = d.endorsement
            Field(
                "Endorsement",
                if (e == null) "Not yet endorsed"
                else "Endorsed by ${e.by ?: "the adviser"} on ${RequestFormat.timestamp(e.at)}" +
                    (e.comments?.takeIf { it.isNotBlank() }?.let { ": “$it”" } ?: ""),
            )
        }
        Field("Submitted by", listOfNotNull(d.submitted_by_name, d.submitted_by_email).joinToString(" · "))
        Field("Submitted on", RequestFormat.timestamp(d.submission_date))
        Field("Source of funds", d.source_of_funds)
    }

    if (!d.description.isNullOrBlank()) {
        Section("Description") { Text(d.description, style = MaterialTheme.typography.bodyMedium) }
    }

    d.qr?.let { qr ->
        Section("QR code") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                // Same reason as for documents: use the app's own address, not one built from APP_URL.
                if (qr.image_url != null && !qr.code.isNullOrBlank()) {
                    RemoteImage(Api.WEB_URL + "assets/qrcodes/${qr.code}.png", "QR code for ${d.reference_code}", 200.dp)
                }
                Spacer(Modifier.height(8.dp))
                Badge(if (qr.active) "Active" else "Not active", if (qr.active) Tone.Success else Tone.Danger)
                qr.expiration_date?.let {
                    Text("Valid until ${RequestFormat.date(it)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
                Text(
                    "Guards scan this code at the venue to check that the activity is authorized.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    val docs = d.documents.orEmpty()
    Section("Documents (${docs.size})") {
        if (docs.isEmpty()) Text("No documents attached.", style = MaterialTheme.typography.bodyMedium)
        docs.forEachIndexed { i, doc ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
            DocumentRow(doc, downloading = vm.downloadingId == doc.id) {
                vm.downloadDocument(doc) { file -> DocumentFiles.open(context, file)?.let(vm::showActionError) }
            }
        }
    }

    val reschedules = d.reschedules.orEmpty()
    if (reschedules.isNotEmpty()) {
        Section("Reschedule requests") {
            reschedules.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${RequestFormat.dateRange(r.new_date, r.new_end_date)} · ${RequestFormat.timeRange(r.new_start_time, r.new_end_time)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Badge((r.status ?: "pending").replaceFirstChar { it.uppercase() }, RequestFormat.rescheduleTone(r.status))
                }
                SmallText(listOfNotNull(r.reason, r.reason_details?.takeIf { it.isNotBlank() }).joinToString(": "))
                if (!r.decision_reason.isNullOrBlank() || !r.decision_details.isNullOrBlank()) {
                    SmallText("OSAS: " + listOfNotNull(r.decision_reason, r.decision_details?.takeIf { it.isNotBlank() }).joinToString(": "))
                }
                SmallText("Requested ${RequestFormat.timestamp(r.submission_date)}")
            }
        }
    }

    val history = d.history.orEmpty()
    if (history.isNotEmpty()) {
        Section("History") {
            history.forEachIndexed { i, h ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Badge(RequestFormat.historyLabel(h.action), RequestFormat.historyTone(h.action))
                SmallText(listOfNotNull(h.by, h.by_role).joinToString(" · ") + " · " + RequestFormat.timestamp(h.at))
                h.comments?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }

    // Actions the app doesn't have yet (screens 4 and 7): send the user to the same page on the website.
    val later = p != null && (p.cancel || p.reschedule || p.upload_signed_form || p.resubmit ||
        p.review_documents || p.pre_approve || p.decline || p.accept_scan || p.return_scan || p.revoke || p.office_cancel)
    if (later) {
        Section("More actions") {
            Text(
                "Cancelling, rescheduling, the signed-form upload, resubmitting and OSAS review are coming to the app. " +
                    "Until then, use this request's page on the website.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = { uri.openUri(Api.WEB_URL + "activities/details?id=${d.id}") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text("Open on the website") }
        }
    }
}

@Composable
private fun EndorseCard(vm: RequestsViewModel) {
    var note by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Section("Your endorsement") {
        Text(
            "This request names you as its adviser. Endorse it to tell OSAS you support the activity.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(500) },
            label = { Text("Note (optional)") },
            enabled = !vm.endorsing,
            minLines = 2,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        BusyButton(
            text = if (vm.endorsing) "Endorsing…" else "Endorse this request",
            busy = vm.endorsing,
            onClick = { confirm = true },
        )
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Endorse this request?") },
            text = { Text("The requester and OSAS will be notified. An endorsement can't be taken back.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.endorse(note) }) { Text("Endorse") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DocumentRow(doc: RequestDocument, downloading: Boolean, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(enabled = !downloading, onClick = onOpen).padding(vertical = 4.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(doc.label ?: doc.type ?: "Document", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            SmallText(listOfNotNull(doc.file_name, RequestFormat.fileSize(doc.size_kb).ifEmpty { null }).joinToString(" · "))
            when {
                doc.returned -> Badge("Returned" + (doc.return_reason?.let { ": $it" } ?: ""), Tone.Danger)
                doc.verified -> Badge("Verified", Tone.Success)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (downloading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text("Open", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
            content()
        }
    }
}

/** One "label: value" line; nothing when the value is empty. */
@Composable
private fun Field(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SmallText(text: String) {
    if (text.isBlank()) return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
