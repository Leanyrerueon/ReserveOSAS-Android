@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.requests

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.theme.webColors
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
    /** Opens another page (the hero's "Review in Manage Requests", "Manage in My Requests"). */
    onOpenPage: ((Destination) -> Unit)? = null,
) {
    LaunchedEffect(id) { vm.openDetail(id) }
    val d = vm.detail?.takeIf { it.id == id }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        // The website's page header: the activity's title, "Reference … · Type" under it.
        ScreenHeader(
            d?.title ?: "Request details",
            onBack,
            subtitle = d?.let { listOfNotNull("Reference ${it.reference_code ?: ""}", it.type).joinToString(" · ") },
        )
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
                        d != null -> DetailContent(vm, d, isOwner = d.submitted_by_email.equals(userEmail, ignoreCase = true), terms, onReschedule, onResubmit, reviewOptions, onOpenPage)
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
    onOpenPage: ((Destination) -> Unit)?,
) {
    val context = LocalContext.current
    val p = d.permissions
    val web = MaterialTheme.webColors
    val isOsas = reviewOptions != null || p?.pre_approve == true || p?.revoke == true || p?.office_cancel == true

    // .act-hero: date leaf, status, when and where, and the main buttons for this user.
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, web.border),
        color = web.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(Brush.horizontalGradient(0f to web.activeGreen.copy(alpha = 0.09f), 0.6f to Color.Transparent))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                DateBlock(d.activity_date, large = true)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(d.status, d.status_label)
                    Text(RequestFormat.longDateRange(d.activity_date, d.end_date), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(RequestFormat.timeRange(d.start_time, d.end_time), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = web.muted)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(AppIcons.Pin, null, tint = web.activeText, modifier = Modifier.size(16.dp))
                        Text(
                            listOfNotNull(d.venue, d.campus_name).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (d.has_pending_reschedule == true) Badge("Reschedule pending", Tone.Pending)
                }
            }
            // The website's hero buttons.
            if (onOpenPage != null && isOsas && d.status == "submitted") {
                Button(onClick = { onOpenPage(Destination.ReviewQueue("review")) }, modifier = Modifier.fillMaxWidth()) { Text("Review in Manage Requests") }
            }
            if (onOpenPage != null && isOsas && d.status == "pre_approved") {
                Button(onClick = { onOpenPage(Destination.ReviewQueue("signing")) }, modifier = Modifier.fillMaxWidth()) { Text("Open in Awaiting signatures") }
            }
            if (p?.reschedule == true) {
                OutlinedButton(onClick = { onReschedule(d.id) }, modifier = Modifier.fillMaxWidth()) { Text("Request a reschedule") }
            }
            if (onOpenPage != null && isOwner && !isOsas) {
                OutlinedButton(onClick = { onOpenPage(Destination.Requests) }, modifier = Modifier.fillMaxWidth()) { Text("Manage in My Requests") }
            }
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
                "OSAS declined this request. See the reason in the Timeline below, fix what's needed, and send it again. " +
                    "It keeps its reference code, and the PDFs already attached still count.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = { onResubmit(d.id) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Edit and resubmit") }
        }
    }

    // .act-card "Details": the website's fields, in its order; optional ones only when they apply.
    Section("Details") {
        val details = buildList {
            add("Activity type" to (d.type ?: "—"))
            add("Organization / class" to (d.organization?.takeIf { it.isNotBlank() } ?: "—"))
            add("Campus" to (d.campus_name ?: "—"))
            add("Venue" to ((d.venue ?: "") + if (d.is_off_campus == true) " (off-campus)" else ""))
            add("Expected participants" to "%,d".format(d.expected_participants ?: 0))
            add("Source of funds" to (d.source_of_funds?.takeIf { it.isNotBlank() } ?: "—"))
            add("Submitted on" to RequestFormat.timestamp(d.submission_date ?: d.created_at))
            add("Last reviewed" to (d.review_date?.let { RequestFormat.timestamp(it) } ?: "Not yet reviewed"))
            d.adviser_name?.takeIf { it.isNotBlank() }?.let { add("Adviser" to it) }
            if (d.office_created == true) add("Filed by" to "OSAS (${d.submitted_by_name ?: "staff"}); lead-time rule not applied")
            d.pre_approved_at?.let { add("Pre-approved" to RequestFormat.timestamp(it) + (d.pre_approved_by_name?.let { n -> " by $n" } ?: "")) }
            if (d.status == "pre_approved") d.signature_due_date?.let { add("Signed form upload due" to RequestFormat.longDate(it)) }
            d.signed_at?.let { add("Signed form accepted" to RequestFormat.timestamp(it) + (d.signed_by_name?.let { n -> " by $n" } ?: "")) }
            d.cancel_category?.let { add("Cancelled because" to it) }
        }
        // .act-dl: two columns.
        details.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(bottom = 14.dp)) {
                pair.forEach { (label, value) -> DetailItem(label, value, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        // .act-submitter-row
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(CircleShape).background(web.activeGreen)) {
                Icon(AppIcons.User, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(d.submitted_by_name ?: "Unknown", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                d.submitted_by_email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = web.muted) }
            }
        }
        // The adviser account named on the request and its (optional) endorsement.
        if (d.adviser_account != null) {
            val e = d.endorsement
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, web.border),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Adviser: ${d.adviser_account.full_name ?: d.adviser_name ?: ""}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (e != null) Badge("Endorsed", Tone.Success) else Badge("Not yet endorsed", Tone.Pending)
                    }
                    if (e != null) {
                        SmallText("by ${e.by ?: "the adviser"} · ${RequestFormat.timestamp(e.at)}")
                        e.comments?.takeIf { it.isNotBlank() }?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
        if (!d.description.isNullOrBlank()) {
            Text(
                "DESCRIPTION",
                fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, color = web.muted,
                modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
            )
            Text(d.description, style = MaterialTheme.typography.bodyMedium)
        }
    }

    // .act-card "Attachments n/m": the checklist of required items, then any other files.
    val docs = d.documents.orEmpty()
    val requirements = d.requirements.orEmpty()
    val latestByType = docs.filter { it.type != "signed_form" }.groupBy { it.type }.mapValues { (_, list) -> list.maxBy { it.id } }
    val attached = requirements.count { latestByType[it.key] != null }
    val verifiedCount = requirements.count { latestByType[it.key]?.verified == true }
    // OSAS checks each item while the request is under review: only the latest file of an item can be ticked.
    val checkable: Set<Int> = if (p?.review_documents == true) latestByType.values.map { it.id }.toSet() else emptySet()
    Section(
        if (requirements.isNotEmpty()) "Attachments $attached/${requirements.size}" else "Attachments",
        badge = if (requirements.isNotEmpty() && isOsas) {
            { Badge("$verifiedCount verified", if (verifiedCount == requirements.size) Tone.Success else Tone.Pending) }
        } else null,
    ) {
        if (checkable.isNotEmpty()) {
            SmallText("Open each PDF and tick it when it is valid. Pre-approval needs every item verified.")
        }
        SubTitle("Required attachments")
        val shown = mutableSetOf<Int>()
        requirements.forEach { req ->
            val list = docs.filter { it.type == req.key }.sortedByDescending { it.id }
            if (list.isEmpty()) {
                MissingDocRow(req.label ?: req.key)
            } else {
                list.forEachIndexed { i, doc ->
                    shown += doc.id
                    DocumentRow(
                        doc,
                        title = req.label ?: doc.label,
                        replaced = i > 0,
                        downloading = vm.downloadingId == doc.id,
                        verifying = vm.actionBusy == "verify:${doc.id}",
                        onVerify = if (doc.id in checkable) { checked -> vm.verifyDocument(doc.id, checked) } else null,
                        verifyEnabled = vm.actionBusy == null,
                    ) { vm.downloadDocument(doc) { file -> DocumentFiles.open(context, file)?.let(vm::showActionError) } }
                }
            }
        }
        // Files that aren't part of the checklist (e.g. older untyped uploads).
        docs.filter { it.type != "signed_form" && it.id !in shown }.forEach { doc ->
            DocumentRow(
                doc, title = doc.label, replaced = false,
                downloading = vm.downloadingId == doc.id,
                verifying = vm.actionBusy == "verify:${doc.id}",
                onVerify = if (doc.id in checkable) { checked -> vm.verifyDocument(doc.id, checked) } else null,
                verifyEnabled = vm.actionBusy == null,
            ) { vm.downloadDocument(doc) { file -> DocumentFiles.open(context, file)?.let(vm::showActionError) } }
        }

        // The generated request form.
        SubTitle("Request form")
        FileRow(
            ext = "PDF",
            title = "Request form",
            subtitle = "Generated from this request, ready to print",
            busy = vm.actionBusy == "form",
            action = "Download",
            enabled = vm.actionBusy == null,
        ) { vm.downloadRequestForm { file -> DocumentFiles.open(context, file)?.let(vm::showActionError) } }

        // The signed request form: scans of the wet-signed form, newest first.
        val scans = docs.filter { it.type == "signed_form" }.sortedByDescending { it.id }
        if (scans.isNotEmpty() || d.status == "pre_approved" || d.signed_at != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)) {
                Text("Signed request form", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                when {
                    d.signed_at != null -> Badge("Accepted", Tone.Success)
                    scans.firstOrNull()?.let { !it.returned } == true -> Badge("Waiting for OSAS", Tone.Pending)
                    else -> Badge("Not uploaded", Tone.Pending)
                }
            }
            if (scans.isEmpty()) SmallText("No signed form has been uploaded yet.")
            scans.forEachIndexed { i, doc ->
                DocumentRow(
                    doc,
                    title = doc.label ?: "Signed request form",
                    replaced = i > 0 && !doc.verified,
                    downloading = vm.downloadingId == doc.id,
                    statusBadge = when {
                        doc.verified || (i == 0 && d.signed_at != null) -> "Accepted" to Tone.Success
                        doc.returned -> "Returned" to Tone.Danger
                        i == 0 -> "Waiting for OSAS" to Tone.Pending
                        else -> "Replaced" to Tone.Danger
                    },
                ) { vm.downloadDocument(doc) { file -> DocumentFiles.open(context, file)?.let(vm::showActionError) } }
            }
        }
    }

    // .act-card "Timeline": the submission, every reviewer action and the reschedule requests, oldest first.
    Section("Timeline") {
        val entries = buildList {
            add(TimelineEntry(d.submission_date ?: d.created_at, Tone.Info, "Request submitted", "by ${d.submitted_by_name ?: "Unknown"}", null))
            d.history.orEmpty().forEach { h ->
                add(TimelineEntry(h.at, RequestFormat.historyTone(h.action), RequestFormat.historyLabel(h.action),
                    "by ${h.by ?: "Reviewer"}" + (h.by_role?.let { " ($it)" } ?: ""), h.comments?.takeIf { it.isNotBlank() }))
            }
            d.reschedules.orEmpty().forEach { r ->
                add(TimelineEntry(
                    r.submission_date,
                    when (r.status) { "approved" -> Tone.Success; "rejected" -> Tone.Danger; else -> Tone.Info },
                    "Reschedule " + when (r.status) { "pending" -> "requested"; "approved" -> "approved"; else -> "declined" },
                    "to ${RequestFormat.date(r.new_date)}, ${RequestFormat.timeRange(r.new_start_time, r.new_end_time)}",
                    listOfNotNull(r.reason, r.reason_details?.takeIf { it.isNotBlank() }).joinToString(" — ").ifBlank { null },
                    withdrawId = if (isOwner && r.status == "pending") r.reschedule_id else null,
                ))
            }
        }.sortedBy { it.at ?: "" }
        entries.forEachIndexed { i, e -> TimelineItem(e, last = i == entries.lastIndex, vm) }
    }

    // .act-card "QR verification"
    d.qr?.let { qr ->
        Section("QR verification") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Badge(if (qr.active) "Active" else "Inactive", if (qr.active) Tone.Success else Tone.Danger)
                qr.expiration_date?.let { SmallText("Valid until ${RequestFormat.date(it)}") }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                // Same reason as for documents: use the app's own address, not one built from APP_URL.
                if (qr.image_url != null && !qr.code.isNullOrBlank()) {
                    RemoteImage(Api.WEB_URL + "assets/qrcodes/${qr.code}.png", "QR code for ${d.reference_code}", 200.dp)
                }
                Text(
                    "Guards scan this code at the venue to check that the activity is authorized.",
                    style = MaterialTheme.typography.bodySmall,
                    color = web.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    if (p?.cancel == true) CancelButton(vm)

    // OSAS review actions (screen 7).
    if (p != null && (p.pre_approve || p.decline || p.accept_scan || p.return_scan || p.revoke || p.office_cancel)) {
        OsasActions(vm, d, reviewOptions)
    }
}

private data class TimelineEntry(
    val at: String?,
    val tone: Tone,
    val title: String,
    val text: String,
    val note: String?,
    val withdrawId: Int? = null,
)

/** .act-timeline li: a coloured dot on a line, the title, who, an optional note box, and when. */
@Composable
private fun TimelineItem(e: TimelineEntry, last: Boolean, vm: RequestsViewModel) {
    val web = MaterialTheme.webColors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(22.dp).fillMaxHeight()) {
            if (!last) Box(Modifier.align(Alignment.TopCenter).padding(top = 22.dp).width(2.dp).fillMaxHeight().background(web.border))
            Box(Modifier.padding(top = 4.dp).align(Alignment.TopCenter).size(12.dp).clip(CircleShape).background(e.tone.text))
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, bottom = 18.dp)) {
            Text(e.title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text(e.text, fontSize = 13.5.sp, color = web.muted)
            e.note?.let {
                Text(
                    it,
                    fontSize = 13.5.sp,
                    modifier = Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background).padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            Text(RequestFormat.timestamp(e.at), fontSize = 12.sp, color = web.muted, modifier = Modifier.padding(top = 4.dp))
            e.withdrawId?.let { id -> WithdrawButton(busy = vm.actionBusy == "withdraw") { vm.withdrawReschedule(id) } }
        }
    }
}

/** .act-dl dt/dd */
@Composable
private fun DetailItem(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.36.sp, color = MaterialTheme.webColors.muted, modifier = Modifier.padding(bottom = 2.dp))
        Text(value, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** .act-files-title */
@Composable
private fun SubTitle(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
}

/** .act-doc--missing: a required item with no file yet (dashed look, muted). */
@Composable
private fun MissingDocRow(label: String) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .dashedBorder(web.border, 12.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text("—", color = web.muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = web.muted)
            Text("Not attached", style = MaterialTheme.typography.bodySmall, color = web.muted)
        }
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

/** .act-docs li: file type box, the item's name and file, its badges, and View (and the OSAS tick). */
@Composable
private fun DocumentRow(
    doc: RequestDocument,
    title: String?,
    replaced: Boolean,
    downloading: Boolean,
    verifying: Boolean = false,
    /** OSAS while reviewing: tick the file as valid (null = not checkable). */
    onVerify: ((Boolean) -> Unit)? = null,
    verifyEnabled: Boolean = true,
    /** Overrides the usual Valid / Returned badge (the signed form's own states). */
    statusBadge: Pair<String, Tone>? = null,
    onOpen: () -> Unit,
) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .alpha(if (replaced) 0.6f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, web.border, RoundedCornerShape(12.dp))
            .clickable(enabled = !downloading, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(web.activeLight),
        ) {
            Text(
                doc.file_name?.substringAfterLast('.', "pdf")?.uppercase()?.take(4) ?: "PDF",
                color = web.activeText, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title ?: doc.label ?: doc.type ?: "Document", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            SmallText(listOfNotNull(doc.file_name, RequestFormat.fileSize(doc.size_kb).ifEmpty { null }).joinToString(" · "))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    statusBadge != null -> Badge(statusBadge.first, statusBadge.second)
                    replaced -> Badge("Replaced", Tone.Danger)
                    doc.returned -> Badge("Returned" + (doc.return_reason?.let { ": $it" } ?: ""), Tone.Danger)
                    doc.verified -> Badge("Valid", Tone.Success)
                }
            }
        }
        if (downloading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text("View", color = web.activeText, style = MaterialTheme.typography.labelLarge)
        }
        if (onVerify != null) {
            if (verifying) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Checkbox(checked = doc.verified, onCheckedChange = onVerify, enabled = verifyEnabled)
            }
        }
    }
}

/** A generated file (the request form): same look as a document row, with its action. */
@Composable
private fun FileRow(ext: String, title: String, subtitle: String, busy: Boolean, action: String, enabled: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, web.border, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(web.activeLight)) {
            Text(ext, color = web.activeText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            SmallText(subtitle)
        }
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Text(action, color = web.activeText, style = MaterialTheme.typography.labelLarge)
    }
}

/** .act-card: white card, 16px corners, 20px padding, a 16px bold title (and an optional badge beside it). */
@Composable
private fun Section(title: String, badge: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.webColors.card,
        border = BorderStroke(1.dp, MaterialTheme.webColors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                badge?.invoke()
            }
            content()
        }
    }
}

/** A dashed rounded outline (.act-doc--missing). */
private fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    val stroke = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
    drawRoundRect(color = color, style = stroke, cornerRadius = CornerRadius(radius.toPx()))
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
