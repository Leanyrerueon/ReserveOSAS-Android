@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.requests

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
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
import com.ucc.reserveosas.model.ReviewOptions
import com.ucc.reserveosas.model.RequestDocument
import com.ucc.reserveosas.requests.DocumentFiles
import com.ucc.reserveosas.requests.RequestsViewModel
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.RemoteImage
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.components.TermsBlock
import com.ucc.reserveosas.ui.review.CancelActivityDialog
import com.ucc.reserveosas.ui.review.ReasonDialog

/**
 * Screen 2b: one request (GET requests/show), its documents, QR code, history, endorsing, and the
 * requester's actions (screen 4): cancel, signed form, reschedule, resubmit. Buttons follow `permissions`.
 * [userEmail] tells whether this is the signed-in user's own request (to withdraw a reschedule).
 */
@Composable
fun RequestDetailScreen(
    vm: RequestsViewModel,
    id: Int,
    userEmail: String,
    terms: List<String>?,
    onBack: () -> Unit,
    onReschedule: (Int) -> Unit,
    onResubmit: (Int) -> Unit,
    /** OSAS only (screen 7): the reason lists for the review actions; null for everyone else. */
    reviewOptions: ReviewOptions? = null,
) {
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
                        d != null -> DetailContent(vm, d, isOwner = d.submitted_by_email.equals(userEmail, ignoreCase = true), terms, onReschedule, onResubmit, reviewOptions)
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
private fun DetailContent(
    vm: RequestsViewModel,
    d: RequestDetail,
    isOwner: Boolean,
    terms: List<String>?,
    onReschedule: (Int) -> Unit,
    onResubmit: (Int) -> Unit,
    reviewOptions: ReviewOptions?,
) {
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
    if (p?.upload_signed_form == true) SignedFormCard(vm, d, terms)
    if (p?.resubmit == true) {
        Section("Declined") {
            Text(
                "OSAS declined this request. See the reason in History below, fix what's needed, and send it again. " +
                    "It keeps its reference code, and the PDFs already attached still count.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = { onResubmit(d.id) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Edit and resubmit") }
        }
    }
    if (p?.reschedule == true) {
        OutlinedButton(onClick = { onReschedule(d.id) }, modifier = Modifier.fillMaxWidth()) { Text("Request a new schedule") }
    }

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
    // OSAS checks each item while the request is under review: only the latest file of an item can be ticked.
    val checkable: Set<Int> = if (p?.review_documents == true) {
        docs.filter { it.type != "signed_form" }.groupBy { it.type }.values.map { list -> list.maxBy { it.id }.id }.toSet()
    } else emptySet()
    Section("Documents (${docs.size})") {
        if (docs.isEmpty()) Text("No documents attached.", style = MaterialTheme.typography.bodyMedium)
        if (checkable.isNotEmpty()) {
            val done = docs.count { it.id in checkable && it.verified }
            SmallText("Open each PDF and tick it when it is valid ($done of ${checkable.size} verified). Pre-approval needs every item verified.")
        }
        docs.forEachIndexed { i, doc ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
            DocumentRow(
                doc,
                downloading = vm.downloadingId == doc.id,
                verifying = vm.actionBusy == "verify:${doc.id}",
                onVerify = if (doc.id in checkable) { checked -> vm.verifyDocument(doc.id, checked) } else null,
                verifyEnabled = vm.actionBusy == null,
            ) {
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
                if (isOwner && r.status == "pending" && r.reschedule_id != null) {
                    WithdrawButton(busy = vm.actionBusy == "withdraw") { vm.withdrawReschedule(r.reschedule_id) }
                }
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

    if (p?.cancel == true) CancelButton(vm)

    // OSAS review actions (screen 7).
    if (p != null && (p.pre_approve || p.decline || p.accept_scan || p.return_scan || p.revoke || p.office_cancel)) {
        OsasActions(vm, d, reviewOptions)
    }
}

/** The review buttons OSAS may use on this request right now (from `permissions`). */
@Composable
private fun OsasActions(vm: RequestsViewModel, d: RequestDetail, options: ReviewOptions?) {
    val p = d.permissions ?: return
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = vm.actionBusy != null
    val other = options?.other_reason ?: "Others"
    val detailsMax = options?.details_max ?: 500

    Section("OSAS review") {
        if (p.pre_approve || p.decline) {
            SmallText("Pre-approving lets the requester print the form for wet signatures; the date and venue are checked again first.")
            if (p.pre_approve) {
                BusyButton(
                    text = if (vm.actionBusy == "decide") "Saving…" else "Pre-approve",
                    busy = vm.actionBusy == "decide",
                    enabled = !busy,
                    onClick = { dialog = "pre_approve" },
                )
            }
            if (p.decline) {
                OutlinedButton(onClick = { dialog = "decline" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Decline", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (p.accept_scan || p.return_scan) {
            SmallText("The requester uploaded the wet-signed form. Open it under Documents (Signed request form) before deciding.")
            if (p.accept_scan) {
                BusyButton(
                    text = if (vm.actionBusy == "sign") "Saving…" else "Accept signed form",
                    busy = vm.actionBusy == "sign",
                    enabled = !busy,
                    onClick = { dialog = "accept" },
                )
            }
            if (p.return_scan) {
                OutlinedButton(onClick = { dialog = "return" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Return the scan")
                }
            }
        }
        if (p.revoke) {
            OutlinedButton(onClick = { dialog = "revoke" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (vm.actionBusy == "revoke") "Revoking…" else "Revoke pre-approval", color = MaterialTheme.colorScheme.error)
            }
        }
        if (p.office_cancel) {
            OutlinedButton(onClick = { dialog = "cancel" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (vm.actionBusy == "office-cancel") "Cancelling…" else "Cancel this activity", color = MaterialTheme.colorScheme.error)
            }
        }
        if (options == null && (p.decline || p.return_scan || p.revoke || p.office_cancel)) {
            SmallText("Loading the reason lists…")
        }
    }

    val close = { dialog = null }
    when (dialog) {
        "pre_approve" -> ConfirmDialog(
            "Pre-approve this request?",
            "The requester is notified and can print the request form for wet signatures.",
            "Pre-approve", onConfirm = { close(); vm.preApprove() }, onDismiss = close,
        )
        "accept" -> ConfirmDialog(
            "Accept the signed form?",
            "The activity becomes approved and its QR code is issued.",
            "Accept", onConfirm = { close(); vm.acceptScan() }, onDismiss = close,
        )
        "decline" -> if (options != null) ReasonDialog(
            "Decline this request?", "The requester can fix it and resubmit it with the same reference code.",
            options.decline_reasons.orEmpty(), other, detailsMax, "Decline",
            onConfirm = { reason, details -> close(); vm.decline(reason, details) }, onDismiss = close,
        )
        "return" -> if (options != null) ReasonDialog(
            "Return the scan?",
            "The requester gets ${options.scan_return_grace_days ?: 2} more days to upload a new scan.",
            options.scan_return_reasons.orEmpty(), other, detailsMax, "Return",
            onConfirm = { reason, details -> close(); vm.returnScan(reason, details) }, onDismiss = close,
        )
        "revoke" -> if (options != null) ReasonDialog(
            "Revoke the pre-approval?", "The request is declined and the venue is freed.",
            options.decline_reasons.orEmpty(), other, detailsMax, "Revoke",
            onConfirm = { reason, details -> close(); vm.revoke(reason, details) }, onDismiss = close,
        )
        "cancel" -> if (options != null) CancelActivityDialog(
            options.cancel_categories.orEmpty(),
            onConfirm = { category, reason -> close(); vm.officeCancel(category, reason) },
            onDismiss = close,
        )
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Pre-approved: get the form, print and wet-sign it, then upload the scan (POST requests/signed-form). */
@Composable
private fun SignedFormCard(vm: RequestsViewModel, d: RequestDetail, terms: List<String>?) {
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickSignedForm(uri)
    }
    val busy = vm.actionBusy != null
    val current = d.documents.orEmpty().lastOrNull { it.type == "signed_form" }
    Section("Signed request form") {
        Text(
            "1. Get the request form and print it.\n2. Have it wet-signed.\n3. Scan it as one PDF and upload it here." +
                (d.signature_due_date?.let { "\nUpload by ${RequestFormat.date(it)}." } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(
            onClick = { vm.downloadRequestForm { file -> DocumentFiles.open(context, file)?.let(vm::showActionError) } },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) { Text(if (vm.actionBusy == "form") "Getting the form…" else "Get the request form (PDF)") }

        current?.let { doc ->
            SmallText("Uploaded: ${doc.file_name ?: "signed form"} · ${RequestFormat.timestamp(doc.uploaded_at)}")
            if (doc.returned) {
                Badge("Returned by OSAS" + (doc.return_reason?.let { ": $it" } ?: ""), Tone.Danger)
                SmallText("Upload a new scan below.")
            } else {
                SmallText("OSAS will check it. You can replace it until they accept it.")
            }
        }

        val picked = vm.signedPdf
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                picked?.let { "✓ ${it.name} · ${RequestFormat.fileSize((it.sizeBytes / 1024).toInt())}" } ?: "No scan chosen",
                style = MaterialTheme.typography.bodySmall,
                color = if (picked != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (picked != null) TextButton(onClick = vm::removeSignedForm, enabled = !busy) { Text("Remove") }
            TextButton(onClick = { pick.launch(arrayOf("application/pdf")) }, enabled = !busy) {
                Text(if (picked != null) "Replace" else "Choose PDF")
            }
        }
        if (picked != null) {
            TermsBlock(terms, vm.signedAgree, { vm.signedAgree = it }, enabled = !busy)
            BusyButton(
                text = if (vm.actionBusy == "signed") "Uploading…" else if (current != null) "Upload new scan" else "Upload signed form",
                busy = vm.actionBusy == "signed",
                enabled = !busy || vm.actionBusy == "signed",
                onClick = vm::uploadSignedForm,
            )
        }
    }
}

@Composable
private fun CancelButton(vm: RequestsViewModel) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { confirm = true },
        enabled = vm.actionBusy == null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (vm.actionBusy == "cancel") "Cancelling…" else "Cancel this request", color = MaterialTheme.colorScheme.error)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Cancel this request?") },
            text = { Text("OSAS will be told it is cancelled, and a pending reschedule request is closed too. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.cancelRequest() }) { Text("Cancel request") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep it") } },
        )
    }
}

@Composable
private fun WithdrawButton(busy: Boolean, onWithdraw: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }, enabled = !busy) { Text(if (busy) "Withdrawing…" else "Withdraw this reschedule request") }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Withdraw the reschedule request?") },
            text = { Text("The activity keeps its current schedule.") },
            confirmButton = { TextButton(onClick = { confirm = false; onWithdraw() }) { Text("Withdraw") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep it") } },
        )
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
private fun DocumentRow(
    doc: RequestDocument,
    downloading: Boolean,
    verifying: Boolean = false,
    /** OSAS while reviewing: tick the file as valid (null = not checkable). */
    onVerify: ((Boolean) -> Unit)? = null,
    verifyEnabled: Boolean = true,
    onOpen: () -> Unit,
) {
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
        if (onVerify != null) {
            if (verifying) {
                CircularProgressIndicator(Modifier.padding(start = 12.dp).size(20.dp), strokeWidth = 2.dp)
            } else {
                Checkbox(checked = doc.verified, onCheckedChange = onVerify, enabled = verifyEnabled)
            }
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
