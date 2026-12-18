package com.ucc.reserveosas.ui.newrequest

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
        ScreenHeader(
            when {
                vm.officeMode -> "File for an organizer"
                vm.resubmitId != null -> "Edit and resubmit"
                vm.draftId != null -> "Draft"
                else -> "New request"
            },
            onBack,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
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
            Section("Activity") {
                OutlinedTextField(
                    value = vm.title, onValueChange = { vm.title = it.take(200) }, enabled = enabled,
                    label = { Text("Activity title") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                DropdownField(
                    label = "Activity type",
                    selectedText = if (vm.isOtherType) "Other (specify)" else vm.activityType,
                    items = vm.activityTypes.map { it.name } + NewRequestViewModel.OTHER_TYPE,
                    itemText = { if (it == NewRequestViewModel.OTHER_TYPE) "Other (specify)" else it },
                    onSelect = vm::selectType,
                    placeholder = "Choose a type",
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.isOtherType) {
                    OutlinedTextField(
                        value = vm.otherType, onValueChange = { vm.otherType = it.take(50) }, enabled = enabled,
                        label = { Text("Specify the activity type") }, placeholder = { Text("e.g. Sports Fest") },
                        supportingText = { Text("Add an end date below if it runs for more than one day.") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = vm.description, onValueChange = { vm.description = it }, enabled = enabled,
                    label = { Text("Objectives / description") }, minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.participants,
                    onValueChange = { v -> vm.participants = v.filter { it.isDigit() }.take(6) },
                    enabled = enabled,
                    label = { Text("Expected participants (how many)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.funds, onValueChange = { vm.funds = it.take(150) }, enabled = enabled,
                    label = { Text("Source of funds (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }

            Section("Organizer") {
                DropdownField(
                    label = "Campus",
                    selectedText = o.campuses.orEmpty().firstOrNull { it.id == vm.campusId }?.name ?: "",
                    items = o.campuses.orEmpty(),
                    itemText = { it.name ?: "" },
                    onSelect = { vm.selectCampus(it.id) },
                    enabled = enabled && !campusLocked,
                    placeholder = "Choose a campus",
                    supportingText = if (campusLocked) {
                        if (vm.officeMode) "Staff file for their own campus." else "You file requests for your own campus."
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.organizer, onValueChange = { vm.organizer = it.take(150) }, enabled = enabled,
                    label = { Text("Organization / class") }, placeholder = { Text("e.g. Supreme Student Council or BSCS-3A") },
                    supportingText = { Text("The organization or the class/section holding the activity.") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.adviserName, onValueChange = { vm.adviserName = it.take(150) }, enabled = enabled,
                    label = { Text("Adviser (optional)") },
                    supportingText = { Text("Name of the organization or class adviser.") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (vm.advisers.isNotEmpty()) {
                    DropdownField(
                        label = "Adviser's ReserveOSAS account (optional)",
                        selectedText = vm.advisers.firstOrNull { it.id == vm.adviserUserId }?.full_name ?: "None (adviser not on ReserveOSAS)",
                        items = listOf<Int?>(null) + vm.advisers.map { it.id },
                        itemText = { id -> vm.advisers.firstOrNull { it.id == id }?.full_name ?: "None (adviser not on ReserveOSAS)" },
                        onSelect = { vm.adviserUserId = it },
                        enabled = enabled,
                        supportingText = "They'll be notified, can view this request and add an endorsement. OSAS reviews it either way.",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Section("Schedule and venue") {
                OffCampusSwitch(vm.offCampus, enabled, if (vm.officeMode) null else vm.leadDays) { vm.setOffCampusChoice(it) }
                DateField(
                    label = if (vm.showEndDate) "Start date" else "Date",
                    value = vm.date,
                    onChange = { vm.date = it },
                    earliest = vm.earliestDate,
                    latest = vm.latestDate,
                    enabled = enabled,
                    supportingText = if (vm.officeMode) "No lead time for office filing. Holidays, closed dates and venue bookings are still checked."
                        else "At least ${vm.leadDays} days from today. OSAS checks holidays and closed dates.",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.showEndDate) {
                    DateField(
                        label = if (vm.endDateRequired) "End date" else "End date (optional)",
                        value = vm.endDate,
                        onChange = { vm.endDate = it },
                        earliest = runCatching { java.time.LocalDate.parse(vm.date) }.getOrNull() ?: vm.earliestDate,
                        latest = vm.latestDate,
                        enabled = enabled,
                        clearable = !vm.endDateRequired,
                        supportingText = "For activities that run for more than one day.",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TimeField("Start time", vm.startTime, { vm.startTime = it }, enabled = enabled, modifier = Modifier.fillMaxWidth())
                TimeField("End time", vm.endTime, { vm.endTime = it }, enabled = enabled, modifier = Modifier.fillMaxWidth())
                VenueField(vm, enabled)
            }

            Section("Attachments") {
                Text(
                    "Every item is required. Attach one scanned PDF per item, up to ${vm.maxMb} MB each. " +
                        "Photos or pictures of documents are not accepted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                vm.requiredDocuments.forEachIndexed { i, doc ->
                    if (i > 0) HorizontalDivider()
                    DocumentSlot(vm, doc, enabled) {
                        pendingKey = doc.key
                        pickPdf.launch(arrayOf("application/pdf"))
                    }
                }
            }

            Terms(vm, enabled)

            vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
            vm.notice?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }

            BusyButton(
                text = when {
                    vm.submitting -> "Sending…"
                    vm.officeMode -> "File as pre-approved"
                    vm.resubmitId != null -> "Resubmit request"
                    else -> "Submit request"
                },
                busy = vm.submitting,
                enabled = enabled,
                onClick = { vm.submit(onDone) },
            )
            if (vm.resubmitId == null && !vm.officeMode) {
                OutlinedButton(onClick = vm::saveDraft, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(if (vm.savingDraft) "Saving…" else "Save as draft")
                }
                Text(
                    "Not ready yet? Save it and finish later from Drafts. Drafts aren't sent to OSAS and don't reserve the date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
/** [leadDays] null = no lead-time rule (OSAS office filing). */
private fun OffCampusSwitch(checked: Boolean, enabled: Boolean, leadDays: Int?, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("This is an off-campus activity", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                when {
                    leadDays == null -> "Held outside the university: needs 3 more attachments."
                    checked -> "Needs $leadDays days' notice and 3 more attachments."
                    else -> "Held outside the university: needs more notice and 3 more attachments."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** Venue: type it, or pick one of the campus's venues. */
@Composable
private fun VenueField(vm: NewRequestViewModel, enabled: Boolean) {
    OutlinedTextField(
        value = vm.venue, onValueChange = { vm.venue = it.take(150) }, enabled = enabled,
        label = { Text("Venue") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (vm.venues.isNotEmpty()) {
        DropdownField(
            label = "Or choose a venue",
            selectedText = "",
            items = vm.venues,
            itemText = { v -> v.name + (v.capacity?.let { " (up to $it)" } ?: "") },
            onSelect = { vm.venue = it.name },
            placeholder = "${vm.venues.size} venues on this campus",
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    vm.venues.firstOrNull { it.name.equals(vm.venue.trim(), ignoreCase = true) }?.capacity?.let { cap ->
        val n = vm.participants.toIntOrNull()
        if (n != null && n > cap) {
            Text(
                "This venue holds up to $cap people; you expect $n.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun DocumentSlot(vm: NewRequestViewModel, doc: RequiredDocument, enabled: Boolean, onPick: () -> Unit) {
    val picked = vm.picked[doc.key]
    val saved = vm.draftDocs[doc.key]
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(doc.label ?: doc.key, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            val status = when {
                picked != null -> "✓ ${picked.name} · ${RequestFormat.fileSize((picked.sizeBytes / 1024).toInt())}"
                saved != null -> "✓ ${saved.name ?: "Saved"} " + if (vm.resubmitId != null) "(already attached)" else "(saved in the draft)"
                else -> "Required"
            }
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (picked != null || saved != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        if (picked != null) {
            TextButton(onClick = { vm.removePicked(doc.key) }, enabled = enabled) { Text("Remove") }
        }
        TextButton(onClick = onPick, enabled = enabled) {
            Text(if (picked != null || saved != null) "Replace" else "Choose PDF")
        }
    }
}

@Composable
private fun Terms(vm: NewRequestViewModel, enabled: Boolean) {
    val rules = vm.options?.rules
    Section(rules?.terms_title ?: DefaultTerms.TITLE) {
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
