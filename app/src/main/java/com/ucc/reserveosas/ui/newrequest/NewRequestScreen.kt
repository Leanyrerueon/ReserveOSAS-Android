package com.ucc.reserveosas.ui.newrequest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.ui.calendar.AvailabilityCalendar
import com.ucc.reserveosas.ui.calendar.AvailabilityLegend
import com.ucc.reserveosas.ui.calendar.CalendarDateField
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.CardField
import com.ucc.reserveosas.ui.components.FormHint
import com.ucc.reserveosas.ui.components.FormPanel
import com.ucc.reserveosas.ui.components.LabeledField
import com.ucc.reserveosas.ui.components.TimeRangeSummary
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.Tone
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import com.ucc.reserveosas.model.RequiredDocument
import com.ucc.reserveosas.model.SubmitResult
import com.ucc.reserveosas.newrequest.NewRequestViewModel
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.DateField
import com.ucc.reserveosas.ui.components.DefaultTerms
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.components.TermsBlock
import com.ucc.reserveosas.ui.components.TimeField
import com.ucc.reserveosas.ui.requests.RequestFormat

/**
 * Screen 3: New Request, a draft opened from Drafts, or (screen 4, [resubmitId]) a declined request
 * to fix and resubmit. [onDone] gets the request's id and a message to show on its details.
 */
@Composable
fun NewRequestScreen(
    vm: NewRequestViewModel,
    draftId: Int?,
    resubmitId: Int? = null,
    /** OSAS filing for an organizer (screen 7b); [officeCampusId] locks staff to their campus. */
    office: Boolean = false,
    officeCampusId: Int? = null,
    onBack: () -> Unit,
    onDone: (requestId: Int, message: String) -> Unit,
) {
    LaunchedEffect(draftId, resubmitId, office) {
        when {
            office -> vm.openOffice(officeCampusId)
            resubmitId != null -> vm.openResubmit(resubmitId)
            else -> vm.open(draftId)
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        // The website's page header for each mode.
        ScreenHeader(
            when {
                vm.officeMode -> "File a Request (OSAS)"
                vm.resubmitId != null -> "Edit and Resubmit Request"
                else -> "New Activity Request"
            },
            onBack,
            subtitle = when {
                vm.officeMode -> "For activities OSAS files itself. The lead-time rule does not apply; the request starts as Pre-approved and still needs the wet-signed form."
                vm.resubmitId != null -> "Update the details below, then resubmit ${vm.resubmitReference ?: "the request"} for review."
                else -> "Check availability on the calendar, then fill out the details to submit your request for review."
            },
        )
        val o = vm.options
        when {
            o == null && vm.optionsError != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            ) {
                Text(vm.optionsError!!, textAlign = TextAlign.Center)
                OutlinedButton(onClick = { vm.loadOptions(force = true) }) { Text("Try again") }
            }
            o == null || vm.formLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> Form(vm, onDone)
        }
    }
}

@Composable
private fun Form(vm: NewRequestViewModel, onDone: (Int, String) -> Unit) {
    val o = vm.options ?: return
    val enabled = !vm.busy
    val campusLocked = vm.campusLocked
    val web = MaterialTheme.webColors
    var reviewing by rememberSaveable { mutableStateOf(false) }

    // One file picker for every slot; [pendingKey] remembers which slot asked.
    var pendingKey by rememberSaveable { mutableStateOf<String?>(null) }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val doc = vm.requiredDocuments.firstOrNull { it.key == pendingKey }
        if (uri != null && doc != null) vm.pickPdf(doc, uri)
        pendingKey = null
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        ) {
            if (vm.officeMode) {
                MessageBox(
                    "Filing for an organizer: the request is saved as pre-approved with its PDFs already checked. " +
                        "Then upload the wet-signed form scan on its details page and accept it.",
                    isError = false,
                )
            }
            if (vm.resubmitId != null) {
                MessageBox(
                    "Editing declined request ${vm.resubmitReference ?: ""}. Fix what OSAS pointed out and resubmit: " +
                        "it keeps its reference code, and the PDFs already attached still count (choosing a new one replaces it).",
                    isError = false,
                )
            }
            if (vm.draftId != null && vm.resubmitId == null && !vm.officeMode) {
                MessageBox("You're continuing a saved draft. \"Save as draft\" updates it; submitting sends it to OSAS.", isError = false)
            }

            // ---- Panel 1: "Check Availability & Pick a Date" (the calendar is the date picker) ----
            FormPanel("Check Availability & Pick a Date") {
                AvailabilityLegend(Modifier.padding(bottom = 8.dp))
                AvailabilityCalendar(
                    selected = vm.date,
                    earliest = vm.earliestDate,
                    latest = vm.latestDate,
                    campusId = vm.campusId,
                    enabled = enabled,
                    onPick = { day ->
                        vm.date = day.toString()
                        if (vm.endDate.isNotBlank() && vm.endDate < vm.date) vm.endDate = ""
                    },
                )
                Text("Tap any open date to select it for this request.", fontSize = 12.8.sp, color = web.muted, modifier = Modifier.padding(top = 12.dp))
            }

            // ---- The fields, with the "Reservation Date" chip on top ----
            FormPanel(null) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DateChip(vm.date)
                    if (!vm.officeMode) {
                        FormHint("Requests need at least ${vm.leadDays} days' notice" + if (vm.offCampus) " for off-campus activities." else ".")
                    }

                    LabeledField("Activity Title") {
                        OutlinedTextField(value = vm.title, onValueChange = { vm.title = it.take(200) }, enabled = enabled, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    LabeledField("Campus", hint = if (campusLocked) { if (vm.officeMode) "Staff file for their own campus." else "You file requests for your own campus." } else null) {
                        DropdownField(
                            label = "",
                            selectedText = o.campuses.orEmpty().firstOrNull { it.id == vm.campusId }?.name ?: "",
                            items = o.campuses.orEmpty(),
                            itemText = { it.name ?: "" },
                            onSelect = { vm.selectCampus(it.id) },
                            enabled = enabled && !campusLocked,
                            placeholder = "Select a campus",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LabeledField("Organization / Class", hint = "The organization or the class/section holding the activity.") {
                        OutlinedTextField(
                            value = vm.organizer, onValueChange = { vm.organizer = it.take(150) }, enabled = enabled,
                            placeholder = { Text("e.g. Supreme Student Council or BSCS-3A") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LabeledField("Adviser", hint = "Optional. Name of the organization or class adviser.") {
                        OutlinedTextField(value = vm.adviserName, onValueChange = { vm.adviserName = it.take(150) }, enabled = enabled, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    if (vm.advisers.isNotEmpty()) {
                        LabeledField("Adviser's ReserveOSAS account", hint = "Optional. They'll be notified, can view this request and add an endorsement. OSAS reviews it either way.") {
                            DropdownField(
                                label = "",
                                selectedText = vm.advisers.firstOrNull { it.id == vm.adviserUserId }?.full_name ?: "None (adviser not on ReserveOSAS)",
                                items = listOf<Int?>(null) + vm.advisers.map { it.id },
                                itemText = { id -> vm.advisers.firstOrNull { it.id == id }?.full_name ?: "None (adviser not on ReserveOSAS)" },
                                onSelect = { vm.adviserUserId = it },
                                enabled = enabled,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    VenueField(vm, enabled)
                    LabeledField("Source of Funds") {
                        OutlinedTextField(value = vm.funds, onValueChange = { vm.funds = it.take(150) }, enabled = enabled, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    LabeledField("Objectives / Description") {
                        OutlinedTextField(value = vm.description, onValueChange = { vm.description = it }, enabled = enabled, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                    LabeledField("Activity Type") {
                        DropdownField(
                            label = "",
                            selectedText = if (vm.isOtherType) "Other (specify)" else vm.activityType,
                            items = vm.activityTypes.map { it.name } + NewRequestViewModel.OTHER_TYPE,
                            itemText = { if (it == NewRequestViewModel.OTHER_TYPE) "Other (specify)" else it },
                            onSelect = vm::selectType,
                            placeholder = "Select an activity type",
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (vm.isOtherType) {
                        LabeledField("Specify the activity type", hint = "Add an end date below if it runs for more than one day.") {
                            OutlinedTextField(
                                value = vm.otherType, onValueChange = { vm.otherType = it.take(50) }, enabled = enabled,
                                placeholder = { Text("e.g. Sports Fest") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (vm.showEndDate) {
                        LabeledField(
                            if (vm.endDateRequired) "End Date" else "End Date (optional)",
                            hint = "Required for multi-day activities." + if (vm.date.isBlank()) " Pick the start date on the calendar first." else "",
                        ) {
                            CalendarDateField(
                                label = "End date",
                                value = vm.endDate,
                                onChange = { vm.endDate = it },
                                earliest = runCatching { LocalDate.parse(vm.date) }.getOrNull() ?: vm.earliestDate,
                                latest = vm.latestDate,
                                campusId = vm.campusId,
                                enabled = enabled && vm.date.isNotBlank(),
                                clearable = !vm.endDateRequired,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    LabeledField("Start Time") { TimeField("", vm.startTime, { vm.startTime = it }, enabled = enabled, modifier = Modifier.fillMaxWidth()) }
                    LabeledField("End Time") { TimeField("", vm.endTime, { vm.endTime = it }, enabled = enabled, modifier = Modifier.fillMaxWidth()) }
                    TimeRangeSummary(vm.startTime, vm.endTime)
                    LabeledField("Expected Participants (How Many)") {
                        OutlinedTextField(
                            value = vm.participants,
                            onValueChange = { v -> vm.participants = v.filter { it.isDigit() }.take(6) },
                            enabled = enabled,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OffCampusSwitch(vm.offCampus, enabled, if (vm.officeMode) null else (vm.options?.rules?.lead_time_off_campus_days ?: 30)) { vm.setOffCampusChoice(it) }
                }
            }

            // ---- Attachments, one slot per item on the paper OSAS form ----
            FormPanel("Attachments") {
                FormHint("Every item below is required. Attach one PDF per item, up to ${vm.maxMb} MB each. Ticking \"This is an off-campus activity\" adds three more items.")
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Only scanned copies are accepted.") }
                        append(" Upload a scanned PDF of each signed document; photos or pictures of documents are not accepted.")
                    },
                    fontSize = 13.sp, color = web.muted,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    vm.requiredDocuments.forEach { doc ->
                        DocumentSlot(vm, doc, enabled, offCampusTag = vm.isOffCampusDocument(doc.key)) {
                            pendingKey = doc.key
                            pickPdf.launch(arrayOf("application/pdf"))
                        }
                    }
                }
            }

            Terms(vm, enabled)

            vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
            vm.notice?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }

            BusyButton(
                text = when {
                    vm.submitting -> "Sending…"
                    vm.officeMode -> "File as Pre-approved"
                    vm.resubmitId != null -> "Resubmit Request"
                    else -> "Submit Request"
                },
                busy = vm.submitting,
                enabled = enabled,
                // The website shows "Review your request" first.
                onClick = { if (vm.checkForReview()) reviewing = true },
            )
            if (vm.resubmitId == null && !vm.officeMode) {
                OutlinedButton(onClick = vm::saveDraft, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(if (vm.savingDraft) "Saving…" else "Save as draft")
                }
                FormHint("Not ready yet? Save it and finish later from My Requests. Drafts aren't sent to OSAS and don't reserve the date.")
            }
        }
    }

    if (reviewing) ReviewDialog(vm, onDismiss = { reviewing = false }) {
        reviewing = false
        vm.submit(onDone)
    }
}

/** .activity-form-date-chip: dashed box with the picked date, or how to pick one. */
@Composable
private fun DateChip(date: String) {
    val web = MaterialTheme.webColors
    val picked = runCatching { LocalDate.parse(date) }.getOrNull()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (picked != null) web.activeLight else MaterialTheme.colorScheme.background)
            .dashed(if (picked != null) web.activeGreen else web.border)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(AppIcons.Calendar, null, tint = if (picked != null) web.activeText else web.muted, modifier = Modifier.size(20.dp))
        Text(
            picked?.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)) ?: "No date selected yet — pick one from the calendar.",
            fontSize = 14.7.sp,
            fontWeight = if (picked != null) FontWeight.SemiBold else FontWeight.Medium,
            color = if (picked != null) web.activeText else web.muted,
        )
    }
}

private fun Modifier.dashed(color: Color): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        cornerRadius = CornerRadius(12.dp.toPx()),
    )
}

/** .offcampus-toggle: a full-width switch card so it isn't missed. [leadDays] null = no lead time (office). */
@Composable
private fun OffCampusSwitch(checked: Boolean, enabled: Boolean, leadDays: Int?, onChange: (Boolean) -> Unit) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) web.activeLight else Color.Transparent)
            .border(1.5.dp, if (checked) web.activeGreen else web.border, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(web.activeLight)) {
            Icon(AppIcons.Pin, null, tint = web.activeText, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("This is an off-campus activity", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (leadDays == null) "Held outside the university. Needs 3 more attachments."
                else "Held outside the university. Needs $leadDays days' notice and 3 more attachments.",
                fontSize = 12.5.sp, color = web.muted,
            )
        }
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = web.activeGreen, checkedThumbColor = Color.White),
        )
    }
}

/** Venue: the campus's venues and "Other" (venue-picker.js), or a text field when it has none. */
@Composable
private fun VenueField(vm: NewRequestViewModel, enabled: Boolean) {
    val venues = vm.venues
    var other by rememberSaveable(vm.campusId) { mutableStateOf(false) }
    val listed = venues.firstOrNull { it.name.equals(vm.venue.trim(), ignoreCase = true) }
    val showText = venues.isEmpty() || other || (vm.venue.isNotBlank() && listed == null)
    LabeledField(
        "Venue",
        hint = listed?.capacity?.let { cap ->
            val n = vm.participants.toIntOrNull()
            if (n != null && n > cap) "This venue holds up to $cap people; you expect $n." else "Holds up to $cap people."
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (venues.isNotEmpty()) {
                DropdownField(
                    label = "",
                    selectedText = when {
                        listed != null -> listed.name
                        showText -> "Other (type the venue)"
                        else -> ""
                    },
                    items = venues.map { it.name } + VENUE_OTHER,
                    itemText = { name -> if (name == VENUE_OTHER) "Other (type the venue)" else venues.first { it.name == name }.let { v -> v.name + (v.capacity?.let { " (up to $it)" } ?: "") } },
                    onSelect = { name ->
                        if (name == VENUE_OTHER) { other = true; if (listed != null) vm.venue = "" } else { other = false; vm.venue = name }
                    },
                    placeholder = "Select a venue",
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showText) {
                OutlinedTextField(
                    value = vm.venue, onValueChange = { vm.venue = it.take(150) }, enabled = enabled,
                    placeholder = { Text(if (venues.isEmpty()) "Where will it be held?" else "Type the venue") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private const val VENUE_OTHER = "\u0000other"

/** .doc-slot: icon, the item's name with *, Off-campus tag, the file, and Choose file / Replace (and ×). */
@Composable
private fun DocumentSlot(vm: NewRequestViewModel, doc: RequiredDocument, enabled: Boolean, offCampusTag: Boolean, onPick: () -> Unit) {
    val web = MaterialTheme.webColors
    val picked = vm.picked[doc.key]
    val saved = vm.draftDocs[doc.key]
    val has = picked != null || saved != null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (has) web.activeLight.copy(alpha = 0.5f) else Color.Transparent)
            .border(1.dp, if (has) web.activeGreen.copy(alpha = 0.5f) else web.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(web.activeLight)) {
            Text(if (has) "✓" else "PDF", color = web.activeText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    buildAnnotatedString {
                        append(doc.label ?: doc.key)
                        withStyle(SpanStyle(color = web.danger)) { append(" *") }
                    },
                    fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (offCampusTag) Badge("Off-campus", Tone.Info)
            }
            Text(
                when {
                    picked != null -> "${picked.name} · ${RequestFormat.fileSize((picked.sizeBytes / 1024).toInt())}"
                    saved != null -> (if (vm.resubmitId != null) "Already attached: " else "Saved in the draft: ") + (saved.name ?: "PDF")
                    else -> "No file chosen"
                },
                fontSize = 12.5.sp,
                color = if (has) web.activeText else web.muted,
                maxLines = 2,
            )
        }
        if (picked != null) {
            TextButton(onClick = { vm.removePicked(doc.key) }, enabled = enabled, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("×", fontSize = 18.sp, color = web.muted)
            }
        }
        OutlinedButton(onClick = onPick, enabled = enabled, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
            Text(if (has) "Replace" else "Choose file", fontSize = 13.sp)
        }
    }
}

/** The website's "Review your request" dialog before sending. */
@Composable
private fun ReviewDialog(vm: NewRequestViewModel, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val o = vm.options
    val rows = buildList {
        add("Activity Title" to vm.title.trim())
        add("Campus" to (o?.campuses.orEmpty().firstOrNull { it.id == vm.campusId }?.name ?: ""))
        add("Organization / Class" to vm.organizer.trim())
        if (vm.adviserName.isNotBlank()) add("Adviser" to vm.adviserName.trim())
        add("Venue" to vm.venue.trim() + if (vm.offCampus) " (off-campus)" else "")
        add("Activity Type" to if (vm.isOtherType) vm.otherType.trim() else vm.activityType)
        add("Date" to RequestFormat.longDate(vm.date))
        if (vm.endDate.isNotBlank()) add("End Date" to RequestFormat.longDate(vm.endDate))
        add("Time" to RequestFormat.timeRange(vm.startTime, vm.endTime))
        add("Expected Participants" to vm.participants)
        if (vm.funds.isNotBlank()) add("Source of Funds" to vm.funds.trim())
        if (vm.description.isNotBlank()) add("Objectives / Description" to vm.description.trim())
        add("Attachments" to "${vm.requiredDocuments.size} PDFs")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review your request") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FormHint("Check the details before sending them to OSAS.", Modifier.padding(bottom = 8.dp))
                rows.forEachIndexed { i, (label, value) ->
                    CardField(label, showDivider = i < rows.lastIndex) { Text(value) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(if (vm.resubmitId != null) "Confirm & Resubmit" else "Confirm & Submit") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Go Back & Edit") } },
    )
}

@Composable
private fun Terms(vm: NewRequestViewModel, enabled: Boolean) {
    val rules = vm.options?.rules
    FormPanel(rules?.terms_title ?: DefaultTerms.TITLE) {
        TermsBlock(rules?.terms, vm.agreeTerms, { vm.agreeTerms = it }, enabled)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
