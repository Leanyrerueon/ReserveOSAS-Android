package com.ucc.reserveosas.ui.admin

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.admin.CatalogKind
import com.ucc.reserveosas.admin.CatalogViewModel
import com.ucc.reserveosas.model.AdminActivityType
import com.ucc.reserveosas.model.AdminCampus
import com.ucc.reserveosas.model.AdminOrganization
import com.ucc.reserveosas.model.AdminVenue
import com.ucc.reserveosas.model.countMap
import com.ucc.reserveosas.model.labelMap
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.Tone

/** One row of a catalog list, whatever its page. */
private data class Row8c(
    val id: Int,
    val title: String,
    val lines: List<String>,
    val active: Boolean,
    val group: String? = null,
)

/**
 * Screen 8c: one Super Admin catalog page ([kind]): the list with an on/off switch per row, and a
 * dialog to add or edit. The server's own checks and messages apply (duplicate names, in use…).
 */
@Composable
fun CatalogScreen(vm: CatalogViewModel, kind: CatalogKind, onBack: () -> Unit) {
    LaunchedEffect(kind) { vm.open(kind) }
    /** The row being edited: an id, 0 = a new one, null = no dialog. */
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmToggle by rememberSaveable { mutableStateOf<Int?>(null) }
    var venueCampus by rememberSaveable { mutableStateOf<Int?>(null) }

    val rows: List<Row8c>? = when (kind) {
        CatalogKind.Campuses -> vm.campuses?.items?.map {
            Row8c(it.campus_id, it.campus_name ?: "", listOfNotNull(it.campus_code?.let { c -> "Code: $c" }), it.active)
        }
        CatalogKind.Organizations -> vm.organizations?.items?.map {
            Row8c(
                it.organization_id, it.organization_name ?: "",
                listOfNotNull(it.organization_type, "Adviser: ${it.adviser_name ?: "none"}"), it.active,
            )
        }
        CatalogKind.Venues -> {
            val usage = vm.venues?.usage.countMap()
            vm.venues?.items?.filter { venueCampus == null || it.campus_id == venueCampus }?.map {
                val used = usage["${it.campus_id}|${it.name.lowercase()}"] ?: 0
                Row8c(
                    it.venue_id, it.name,
                    listOfNotNull(
                        it.capacity?.let { c -> "Up to $c people" } ?: "Capacity not set",
                        "Order ${it.sort_order ?: 0}",
                        "$used request${if (used == 1) "" else "s"}",
                    ),
                    it.is_active, group = it.campus_name,
                )
            }
        }
        CatalogKind.ActivityTypes -> {
            val usage = vm.activityTypes?.usage.countMap()
            val cats = vm.activityTypes?.categories.labelMap()
            vm.activityTypes?.items?.map {
                val used = usage[it.type_name] ?: 0
                Row8c(
                    it.type_id, it.type_name,
                    listOfNotNull(
                        cats[it.category] ?: it.category,
                        if (it.needs_end_date) "Multi-day (needs an end date)" else null,
                        "Order ${it.sort_order ?: 0}",
                        "$used request${if (used == 1) "" else "s"}",
                    ),
                    it.is_active,
                )
            }
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(kind.title, onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (kind) {
                    CatalogKind.Campuses -> "Inactive campuses can't be chosen for new requests or accounts."
                    CatalogKind.Organizations -> "Organizations and their advisers, as on the website."
                    CatalogKind.Venues -> "The venues requesters pick from, per campus. Hidden venues are no longer offered."
                    CatalogKind.ActivityTypes -> "The types on the request form. Reports count them as Curricular or Non-Academic."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (kind == CatalogKind.Venues) {
                val campuses = vm.campuses?.items.orEmpty()
                DropdownField(
                    label = "Campus",
                    selectedText = campuses.firstOrNull { it.campus_id == venueCampus }?.campus_name ?: "All campuses",
                    items = listOf<Int?>(null) + campuses.map { it.campus_id },
                    itemText = { id -> campuses.firstOrNull { it.campus_id == id }?.campus_name ?: "All campuses" },
                    onSelect = { venueCampus = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.venues?.ready == false) {
                    MessageBox("Venues need the database update before they can be managed.", isError = true)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${rows?.size ?: 0} ${kind.title.lowercase()}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Button(onClick = { vm.clearMessages(); editing = 0 }, enabled = vm.busy == null) { Text("Add") }
            }
            if (editing == null) {
                vm.message?.let { MessageBox(it, isError = false, onDismiss = vm::clearMessages) }
                vm.error?.let { MessageBox(it, isError = true, onDismiss = vm::clearMessages) }
            }
        }
        when {
            rows == null && vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            rows.isNullOrEmpty() -> Text(
                "Nothing here yet.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                var lastGroup: String? = null
                rows.forEach { row ->
                    if (row.group != null && row.group != lastGroup) {
                        lastGroup = row.group
                        item(key = "g:${row.group}") {
                            Text(row.group, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    item(key = row.id) {
                        RowCard(
                            row = row,
                            kind = kind,
                            toggling = vm.busy == "toggle:${row.id}",
                            enabled = vm.busy == null,
                            onEdit = { vm.clearMessages(); editing = row.id },
                            onToggle = { confirmToggle = row.id },
                        )
                    }
                }
            }
        }
    }

    editing?.let { id ->
        val close = { editing = null }
        when (kind) {
            CatalogKind.Campuses -> CampusDialog(vm, vm.campuses?.items?.firstOrNull { it.campus_id == id }, close)
            CatalogKind.Organizations -> OrganizationDialog(vm, vm.organizations?.items?.firstOrNull { it.organization_id == id }, close)
            CatalogKind.Venues -> VenueDialog(vm, vm.venues?.items?.firstOrNull { it.venue_id == id }, venueCampus, close)
            CatalogKind.ActivityTypes -> ActivityTypeDialog(vm, vm.activityTypes?.items?.firstOrNull { it.type_id == id }, close)
        }
    }

    confirmToggle?.let { id ->
        val row = rows?.firstOrNull { it.id == id }
        if (row != null) {
            val (verb, effect) = when (kind) {
                CatalogKind.Venues, CatalogKind.ActivityTypes ->
                    if (row.active) "Hide" to "It won't be offered on new requests. Existing requests keep it." else "Show" to "It is offered on new requests again."
                else ->
                    if (row.active) "Deactivate" to "It can't be chosen for new requests or accounts." else "Activate" to "It can be chosen again."
            }
            AlertDialog(
                onDismissRequest = { confirmToggle = null },
                title = { Text("$verb \u201c${row.title}\u201d?") },
                text = { Text(effect) },
                confirmButton = { TextButton(onClick = { confirmToggle = null; vm.toggle(kind, id) }) { Text(verb) } },
                dismissButton = { TextButton(onClick = { confirmToggle = null }) { Text("Cancel") } },
            )
        }
    }
}

@Composable
private fun RowCard(row: Row8c, kind: CatalogKind, toggling: Boolean, enabled: Boolean, onEdit: () -> Unit, onToggle: () -> Unit) {
    val onLabel = if (kind == CatalogKind.Venues || kind == CatalogKind.ActivityTypes) "Shown" else "Active"
    val offLabel = if (kind == CatalogKind.Venues || kind == CatalogKind.ActivityTypes) "Hidden" else "Inactive"
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onEdit),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                row.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Badge(if (row.active) onLabel else offLabel, if (row.active) Tone.Success else Tone.Danger)
            }
            if (toggling) {
                CircularProgressIndicator(Modifier.padding(end = 12.dp).size(20.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = onToggle, enabled = enabled) {
                    Text(
                        when {
                            kind == CatalogKind.Venues || kind == CatalogKind.ActivityTypes -> if (row.active) "Hide" else "Show"
                            else -> if (row.active) "Deactivate" else "Activate"
                        }
                    )
                }
            }
        }
    }
}

/** The shared add/edit dialog frame: fields, the server's error, Save. */
@Composable
private fun EditDialog(vm: CatalogViewModel, title: String, canSave: Boolean, onSave: () -> Unit, onClose: () -> Unit, fields: @Composable () -> Unit) {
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
            TextButton(onClick = onSave, enabled = canSave && vm.busy == null) { Text(if (vm.busy == "save") "Saving…" else "Save") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = vm.busy == null) { Text("Cancel") } },
    )
}

@Composable
private fun CampusDialog(vm: CatalogViewModel, c: AdminCampus?, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(c?.campus_name.orEmpty()) }
    var code by rememberSaveable { mutableStateOf(c?.campus_code.orEmpty()) }
    EditDialog(
        vm, if (c == null) "Add campus" else "Edit campus", name.isNotBlank() && code.isNotBlank(),
        onSave = { vm.save(CatalogKind.Campuses, c?.campus_id, mapOf("campus_name" to name.trim(), "campus_code" to code.trim()), onClose) },
        onClose = onClose,
    ) {
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Campus name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(code, { code = it.take(20) }, label = { Text("Code (short, unique)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun OrganizationDialog(vm: CatalogViewModel, o: AdminOrganization?, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(o?.organization_name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(o?.organization_type.orEmpty()) }
    var adviserId by rememberSaveable { mutableStateOf(o?.adviser_id) }
    val types = vm.organizations?.types.orEmpty()
    val advisers = vm.organizations?.advisers.orEmpty()
    EditDialog(
        vm, if (o == null) "Add organization" else "Edit organization", name.isNotBlank(),
        onSave = {
            vm.save(
                CatalogKind.Organizations, o?.organization_id,
                mapOf("organization_name" to name.trim(), "organization_type" to type.trim(), "adviser_id" to (adviserId ?: "")),
                onClose,
            )
        },
        onClose = onClose,
    ) {
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Organization name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(type, { type = it.take(100) }, label = { Text("Type (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (types.isNotEmpty()) {
            DropdownField(
                label = "Or pick a type in use",
                selectedText = "",
                items = types,
                itemText = { it },
                onSelect = { type = it },
                placeholder = "${types.size} types",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        DropdownField(
            label = "Adviser",
            selectedText = advisers.firstOrNull { it.id == adviserId }?.full_name ?: "None",
            items = listOf<Int?>(null) + advisers.map { it.id },
            itemText = { id -> advisers.firstOrNull { it.id == id }?.full_name ?: "None" },
            onSelect = { adviserId = it },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun VenueDialog(vm: CatalogViewModel, v: AdminVenue?, defaultCampus: Int?, onClose: () -> Unit) {
    val campuses = vm.campuses?.items.orEmpty()
    var campusId by rememberSaveable { mutableStateOf(v?.campus_id ?: defaultCampus) }
    var name by rememberSaveable { mutableStateOf(v?.name.orEmpty()) }
    var capacity by rememberSaveable { mutableStateOf(v?.capacity?.toString().orEmpty()) }
    var order by rememberSaveable { mutableStateOf((v?.sort_order ?: 0).toString()) }
    EditDialog(
        vm, if (v == null) "Add venue" else "Edit venue", campusId != null && name.isNotBlank(),
        onSave = {
            vm.save(
                CatalogKind.Venues, v?.venue_id,
                mapOf(
                    "campus_id" to campusId,
                    "name" to name.trim(),
                    "capacity" to capacity.trim(),             // Empty = not set.
                    "sort_order" to (order.toIntOrNull() ?: 0),
                ),
                onClose,
            )
        },
        onClose = onClose,
    ) {
        DropdownField(
            label = "Campus",
            selectedText = campuses.firstOrNull { it.campus_id == campusId }?.campus_name ?: "",
            items = campuses.map { it.campus_id },
            itemText = { id -> campuses.firstOrNull { it.campus_id == id }?.campus_name ?: "" },
            onSelect = { campusId = it },
            placeholder = "Choose a campus",
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Venue name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            capacity, { s -> capacity = s.filter { it.isDigit() }.take(6) }, label = { Text("Capacity (optional)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            order, { s -> order = s.filter { it.isDigit() || it == '-' }.take(5) }, label = { Text("Order in the list") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ActivityTypeDialog(vm: CatalogViewModel, t: AdminActivityType?, onClose: () -> Unit) {
    val cats = vm.activityTypes?.categories.labelMap().ifEmpty { mapOf("curricular" to "Curricular", "non_academic" to "Non-Academic") }
    var name by rememberSaveable { mutableStateOf(t?.type_name.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(t?.category ?: "curricular") }
    var needsEnd by rememberSaveable { mutableStateOf(t?.needs_end_date ?: false) }
    var order by rememberSaveable { mutableStateOf((t?.sort_order ?: 0).toString()) }
    EditDialog(
        vm, if (t == null) "Add activity type" else "Edit activity type", name.isNotBlank(),
        onSave = {
            vm.save(
                CatalogKind.ActivityTypes, t?.type_id,
                mapOf("type_name" to name.trim(), "category" to category, "needs_end_date" to needsEnd, "sort_order" to (order.toIntOrNull() ?: 0)),
                onClose,
            )
        },
        onClose = onClose,
    ) {
        OutlinedTextField(
            name, { name = it.take(50) }, label = { Text("Type name") }, singleLine = true,
            supportingText = (if (t != null) "Renaming also renames it on past requests, so reports stay together." else null)?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownField(
            label = "Category (for reports)",
            selectedText = cats[category] ?: category,
            items = cats.keys.toList(),
            itemText = { cats[it] ?: it },
            onSelect = { category = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { needsEnd = !needsEnd }) {
            Checkbox(checked = needsEnd, onCheckedChange = { needsEnd = it })
            Text("Runs for several days (the form asks for an end date)", style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedTextField(
            order, { s -> order = s.filter { it.isDigit() || it == '-' }.take(5) }, label = { Text("Order in the list") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
    }
}
