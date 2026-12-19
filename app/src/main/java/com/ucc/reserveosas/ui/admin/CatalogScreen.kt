@file:OptIn(ExperimentalLayoutApi::class)

package com.ucc.reserveosas.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.admin.CatalogKind
import com.ucc.reserveosas.admin.CatalogViewModel
import com.ucc.reserveosas.model.AdminActivityType
import com.ucc.reserveosas.model.AdminCampus
import com.ucc.reserveosas.model.AdminOrganization
import com.ucc.reserveosas.model.AdminVenue
import com.ucc.reserveosas.model.countMap
import com.ucc.reserveosas.model.labelMap
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.DropdownField
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.Badge
import com.ucc.reserveosas.ui.requests.Tone
import com.ucc.reserveosas.ui.theme.webColors

/**
 * Phase 2f-3b: the website's catalog pages on a phone. Campuses and Organizations are card pages
 * (toolbar with search and filters, "Showing a–b of n", "+ Add"); Venues and Activity Types are
 * tables there, shown here as one card per row. Every card has Edit and Deactivate/Activate (or
 * Hide/Show), with the website's confirm wording. The lists come whole, so search and filters
 * run in the app.
 */
@Composable
fun CatalogScreen(vm: CatalogViewModel, kind: CatalogKind, onBack: () -> Unit) {
    LaunchedEffect(kind) { vm.open(kind) }
    /** The row being edited: an id, 0 = a new one, null = no dialog. */
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmToggle by rememberSaveable { mutableStateOf<Int?>(null) }
    var query by rememberSaveable(kind) { mutableStateOf("") }
    var status by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    var orgType by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    var adviser by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    var venueCampus by rememberSaveable { mutableStateOf<Int?>(null) }
    val q = query.trim().lowercase()
    val statusOk = { active: Boolean -> status == null || (status == "active") == active }

    val campuses = vm.campuses?.items?.filter { c ->
        statusOk(c.active) && (q.isEmpty() || listOfNotNull(c.campus_name, c.campus_code).any { it.lowercase().contains(q) })
    }
    val orgs = vm.organizations?.items?.filter { o ->
        statusOk(o.active) &&
            (orgType == null || o.organization_type == orgType) &&
            (adviser == null || (adviser == "yes") == (o.adviser_id != null)) &&
            (q.isEmpty() || listOfNotNull(o.organization_name, o.organization_type, o.adviser_name).any { it.lowercase().contains(q) })
    }
    val venues = vm.venues?.items?.filter { venueCampus == null || it.campus_id == venueCampus }
    val types = vm.activityTypes?.items
    val loaded = when (kind) {
        CatalogKind.Campuses -> vm.campuses != null
        CatalogKind.Organizations -> vm.organizations != null
        CatalogKind.Venues -> vm.venues != null
        CatalogKind.ActivityTypes -> vm.activityTypes != null
    }
    val filtersOn = query.isNotBlank() || status != null || orgType != null || adviser != null
    val clear = { query = ""; status = null; orgType = null; adviser = null }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        when (kind) {
            CatalogKind.Campuses -> ScreenHeader("Manage Campuses", onBack, subtitle = "Add, edit, or deactivate campuses used throughout the system.")
            CatalogKind.Organizations -> ScreenHeader("Manage Organizations", onBack, subtitle = "Add, edit, or deactivate student organizations.")
            CatalogKind.Venues -> ScreenHeader(
                "Venues", onBack,
                subtitle = "The rooms and places of each campus. Requesters pick from this list (or choose Other), so the same venue is always spelled the same way and clashing bookings are caught.",
            )
            CatalogKind.ActivityTypes -> ScreenHeader(
                "Activity Types", onBack,
                subtitle = "The types offered on the request form. The category decides where a request is counted in Reports (Curricular or Non-Academic).",
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (editing == null) {
                vm.message?.let { m -> item { MessageBox(m, isError = false, onDismiss = vm::clearMessages) } }
                vm.error?.let { e -> item { MessageBox(e, isError = true, onDismiss = vm::clearMessages) } }
            }
            val add = { vm.clearMessages(); editing = 0 }
            item {
                when (kind) {
                    CatalogKind.Campuses -> AdminToolbar {
                        AdminSearch(query, { query = it }, "Search name or code…", Modifier.fillMaxWidth())
                        StatusFilter(status) { status = it }
                        CountRow(countText(campuses?.size ?: 0, "campuses"), filtersOn, clear) { Button(onClick = add, enabled = vm.busy == null) { Text("+ Add Campus") } }
                    }
                    CatalogKind.Organizations -> AdminToolbar {
                        AdminSearch(query, { query = it }, "Search name, type or adviser…", Modifier.fillMaxWidth())
                        val typeList = vm.organizations?.items.orEmpty().mapNotNull { it.organization_type?.takeIf { t -> t.isNotBlank() } }.distinct().sorted()
                        DropdownField(
                            label = "Type", selectedText = orgType ?: "All types", items = listOf<String?>(null) + typeList,
                            itemText = { it ?: "All types" }, onSelect = { orgType = it }, modifier = Modifier.fillMaxWidth(),
                        )
                        DropdownField(
                            label = "Adviser",
                            selectedText = when (adviser) { "yes" -> "Has adviser"; "no" -> "No adviser"; else -> "Any adviser" },
                            items = listOf(null, "yes", "no"),
                            itemText = { when (it) { "yes" -> "Has adviser"; "no" -> "No adviser"; else -> "Any adviser" } },
                            onSelect = { adviser = it }, modifier = Modifier.fillMaxWidth(),
                        )
                        StatusFilter(status) { status = it }
                        CountRow(countText(orgs?.size ?: 0, "organizations"), filtersOn, clear) { Button(onClick = add, enabled = vm.busy == null) { Text("+ Add Organization") } }
                    }
                    CatalogKind.Venues -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (vm.venues?.ready == false) MessageBox("Venues need the database update before they can be managed.", isError = true)
                        val campusList = vm.campuses?.items.orEmpty()
                        if (campusList.size > 1) {
                            DropdownField(
                                label = "Campus",
                                selectedText = campusList.firstOrNull { it.campus_id == venueCampus }?.campus_name ?: "All campuses",
                                items = listOf<Int?>(null) + campusList.map { it.campus_id },
                                itemText = { id -> campusList.firstOrNull { it.campus_id == id }?.campus_name ?: "All campuses" },
                                onSelect = { venueCampus = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Button(onClick = add, enabled = vm.busy == null && vm.venues?.ready != false) { Text("+ Add venue") }
                    }
                    CatalogKind.ActivityTypes -> Button(onClick = add, enabled = vm.busy == null) { Text("+ Add type") }
                }
            }

            if (!loaded && vm.loading) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else when (kind) {
                CatalogKind.Campuses ->
                    if (campuses.isNullOrEmpty()) item { AdminEmpty("No campuses match your search.") }
                    else items(campuses, key = { it.campus_id }) { c ->
                        CampusCard(c, vm.busy, onEdit = { vm.clearMessages(); editing = c.campus_id }, onToggle = { confirmToggle = c.campus_id })
                    }
                CatalogKind.Organizations ->
                    if (orgs.isNullOrEmpty()) item { AdminEmpty("No organizations match your search.") }
                    else items(orgs, key = { it.organization_id }) { o ->
                        OrganizationCard(o, vm.busy, onEdit = { vm.clearMessages(); editing = o.organization_id }, onToggle = { confirmToggle = o.organization_id })
                    }
                CatalogKind.Venues -> {
                    val usage = vm.venues?.usage.countMap()
                    if (venues.isNullOrEmpty()) item {
                        Note("No venues yet. Until a campus has venues, its request form keeps the free-text Venue field.")
                    } else items(venues, key = { it.venue_id }) { v ->
                        VenueCard(v, usage["${v.campus_id}|${v.name.lowercase()}"] ?: 0, vm.busy,
                            onEdit = { vm.clearMessages(); editing = v.venue_id }, onToggle = { confirmToggle = v.venue_id })
                    }
                    item { Note("Venues are never deleted, because existing requests use them. Renaming a venue also renames it on that campus's existing requests.") }
                }
                CatalogKind.ActivityTypes -> {
                    val usage = vm.activityTypes?.usage.countMap()
                    val cats = vm.activityTypes?.categories.labelMap()
                    items(types.orEmpty(), key = { it.type_id }) { t ->
                        TypeCard(t, cats[t.category] ?: t.category.orEmpty(), usage[t.type_name] ?: 0, vm.busy,
                            onEdit = { vm.clearMessages(); editing = t.type_id }, onToggle = { confirmToggle = t.type_id })
                    }
                    item { Note("Types are never deleted, because existing requests use them. Renaming a type also renames it on existing requests.") }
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
        // The website's confirm wording for each page.
        val active: Boolean? = when (kind) {
            CatalogKind.Campuses -> vm.campuses?.items?.firstOrNull { it.campus_id == id }?.active
            CatalogKind.Organizations -> vm.organizations?.items?.firstOrNull { it.organization_id == id }?.active
            CatalogKind.Venues -> vm.venues?.items?.firstOrNull { it.venue_id == id }?.is_active
            CatalogKind.ActivityTypes -> vm.activityTypes?.items?.firstOrNull { it.type_id == id }?.is_active
        }
        if (active == null) { confirmToggle = null; return@let }
        val showHide = kind == CatalogKind.Venues || kind == CatalogKind.ActivityTypes
        val verb = if (showHide) (if (active) "Hide" else "Show") else (if (active) "Deactivate" else "Activate")
        val noun = when (kind) {
            CatalogKind.Campuses -> "campus"; CatalogKind.Organizations -> "organization"
            CatalogKind.Venues -> "venue"; CatalogKind.ActivityTypes -> "type"
        }
        val text = when {
            showHide && active -> "It will no longer be offered on the request form. Existing requests keep it."
            showHide -> "It will be offered on the request form again."
            active -> "It will be hidden from users until activated again."
            else -> "It will be available to users again."
        }
        val web = MaterialTheme.webColors
        AlertDialog(
            onDismissRequest = { confirmToggle = null },
            title = { Text("$verb this $noun?") },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = { confirmToggle = null; vm.toggle(kind, id) }) {
                    Text(verb, color = if (active) web.danger else web.activeText)
                }
            },
            dismissButton = { TextButton(onClick = { confirmToggle = null }) { Text("Cancel") } },
        )
    }
}

private fun countText(n: Int, noun: String) = if (n > 0) "Showing 1–$n of $n $noun" else "0 $noun"

@Composable
private fun StatusFilter(status: String?, onSelect: (String?) -> Unit) {
    DropdownField(
        label = "Status",
        selectedText = when (status) { "active" -> "Active"; "inactive" -> "Inactive"; else -> "All statuses" },
        items = listOf(null, "active", "inactive"),
        itemText = { when (it) { "active" -> "Active"; "inactive" -> "Inactive"; else -> "All statuses" } },
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The toolbar's last line: the count, Clear (when filtered) and the add button. */
@Composable
private fun CountRow(count: String, filtersOn: Boolean, onClear: () -> Unit, button: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f)) { AdminCount(count) }
        if (filtersOn) AdminLink("Clear", onClear)
        button()
    }
}

/** .act-muted */
@Composable
private fun Note(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.webColors.muted)
}

@Composable
private fun ActiveBadge(active: Boolean, on: String = "Active", off: String = "Inactive") {
    Badge(if (active) on else off, if (active) Tone.Success else Tone.Danger)
}

/** The row's buttons: Edit, then Deactivate/Activate or Hide/Show (or a spinner while it saves). */
@Composable
private fun CardActions(id: Int, active: Boolean, showHide: Boolean, busy: String?, onEdit: () -> Unit, onToggle: () -> Unit) {
    if (busy == "toggle:$id") {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        return
    }
    AdminBtn("Edit", enabled = busy == null, onClick = onEdit)
    AdminBtn(
        if (showHide) (if (active) "Hide" else "Show") else (if (active) "Deactivate" else "Activate"),
        if (active) AdminBtnStyle.Danger else AdminBtnStyle.Primary,
        enabled = busy == null, onClick = onToggle,
    )
}

/** A campus card: the green cover with the status badge and the code, then the name. */
@Composable
private fun CampusCard(c: AdminCampus, busy: String?, onEdit: () -> Unit, onToggle: () -> Unit) {
    val web = MaterialTheme.webColors
    AdminCard(actions = { CardActions(c.campus_id, c.active, false, busy, onEdit, onToggle) }) {
        Box(
            Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(8.dp))
                .background(if (c.active) web.topBar else web.muted).padding(10.dp),
        ) {
            Box(Modifier.align(Alignment.TopStart)) { ActiveBadge(c.active) }
            Text(
                c.campus_code.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
        AdminTitle(c.campus_name.orEmpty())
    }
}

@Composable
private fun OrganizationCard(o: AdminOrganization, busy: String?, onEdit: () -> Unit, onToggle: () -> Unit) {
    AdminCard(actions = { CardActions(o.organization_id, o.active, false, busy, onEdit, onToggle) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminTitle(o.organization_name.orEmpty(), o.organization_type?.takeIf { it.isNotBlank() } ?: "No type set", Modifier.weight(1f))
            ActiveBadge(o.active)
        }
        AdminMeta("Adviser", o.adviser_name ?: "— none —")
    }
}

/** A row of the website's venues table: Venue, Campus, Capacity, Order, Requests, Status. */
@Composable
private fun VenueCard(v: AdminVenue, used: Int, busy: String?, onEdit: () -> Unit, onToggle: () -> Unit) {
    AdminCard(actions = { CardActions(v.venue_id, v.is_active, true, busy, onEdit, onToggle) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminTitle(v.name, v.campus_name, Modifier.weight(1f))
            ActiveBadge(v.is_active, "Shown", "Hidden")
        }
        AdminMeta("Capacity", v.capacity?.let { "$it people" } ?: "—")
        AdminMeta("Order", (v.sort_order ?: 0).toString())
        AdminMeta("Requests", used.toString())
    }
}

/** A row of the website's activity types table: Order, Type, Category, Needs end date, Requests, Status. */
@Composable
private fun TypeCard(t: AdminActivityType, category: String, used: Int, busy: String?, onEdit: () -> Unit, onToggle: () -> Unit) {
    AdminCard(actions = { CardActions(t.type_id, t.is_active, true, busy, onEdit, onToggle) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminTitle(t.type_name, modifier = Modifier.weight(1f))
            ActiveBadge(t.is_active, "Shown", "Hidden")
        }
        if (category.isNotBlank()) AdminChip(category)
        AdminMeta("Order", (t.sort_order ?: 0).toString())
        AdminMeta("Needs end date", if (t.needs_end_date) "Yes (multi-day)" else "No")
        AdminMeta("Requests", used.toString())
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
        vm, if (c == null) "Add Campus" else "Edit Campus", name.isNotBlank() && code.isNotBlank(),
        onSave = { vm.save(CatalogKind.Campuses, c?.campus_id, mapOf("campus_name" to name.trim(), "campus_code" to code.trim()), onClose) },
        onClose = onClose,
    ) {
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Campus Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(code, { code = it.take(20) }, label = { Text("Campus Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
        vm, if (o == null) "Add Organization" else "Edit Organization", name.isNotBlank(),
        onSave = {
            vm.save(
                CatalogKind.Organizations, o?.organization_id,
                mapOf("organization_name" to name.trim(), "organization_type" to type.trim(), "adviser_id" to (adviserId ?: "")),
                onClose,
            )
        },
        onClose = onClose,
    ) {
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Organization Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
            label = "Adviser (optional)",
            selectedText = advisers.firstOrNull { it.id == adviserId }?.full_name ?: "— none —",
            items = listOf<Int?>(null) + advisers.map { it.id },
            itemText = { id -> advisers.firstOrNull { it.id == id }?.full_name ?: "— none —" },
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
            placeholder = "Select campus",
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(name, { name = it.take(150) }, label = { Text("Venue name") }, placeholder = { Text("e.g. AVR 1, Gymnasium") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            capacity, { s -> capacity = s.filter { it.isDigit() }.take(6) }, label = { Text("Capacity (people, optional)") }, placeholder = { Text("Leave blank if it doesn't matter") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            order, { s -> order = s.filter { it.isDigit() || it == '-' }.take(5) }, label = { Text("Order on the form") }, singleLine = true,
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
            label = "Category (for Reports)",
            selectedText = cats[category] ?: category,
            items = cats.keys.toList(),
            itemText = { cats[it] ?: it },
            onSelect = { category = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { needsEnd = !needsEnd }) {
            Checkbox(checked = needsEnd, onCheckedChange = { needsEnd = it })
            Text("Multi-day (requires an end date)", style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedTextField(
            order, { s -> order = s.filter { it.isDigit() || it == '-' }.take(5) }, label = { Text("Order on the form") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
    }
}
