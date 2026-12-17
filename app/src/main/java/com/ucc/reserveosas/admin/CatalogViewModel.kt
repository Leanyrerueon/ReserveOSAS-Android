package com.ucc.reserveosas.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.ActivityTypeList
import com.ucc.reserveosas.model.CampusList
import com.ucc.reserveosas.model.OrganizationList
import com.ucc.reserveosas.model.VenueList
import kotlinx.coroutines.launch

/** The four Super Admin catalog pages (screen 8c). */
enum class CatalogKind(val title: String, val path: String, val idField: String, val toggle: String) {
    Campuses("Campuses", "campuses", "campus_id", "campuses/toggle-status"),
    Organizations("Organizations", "organizations", "organization_id", "organizations/toggle-status"),
    Venues("Venues", "venues", "venue_id", "venues/toggle"),
    ActivityTypes("Activity types", "activity-types", "type_id", "activity-types/toggle"),
}

/**
 * Screen 8c: campuses, organizations, venues and activity types. Lists come from GET admin/<page>;
 * every change runs the admin page's own action (POST admin/<page>, /update, /toggle…), so the
 * website's checks and messages apply.
 */
class CatalogViewModel : ViewModel() {
    var campuses by mutableStateOf<CampusList?>(null)
        private set
    var organizations by mutableStateOf<OrganizationList?>(null)
        private set
    var venues by mutableStateOf<VenueList?>(null)
        private set
    var activityTypes by mutableStateOf<ActivityTypeList?>(null)
        private set

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    /** The change being saved ("save" or "toggle:<id>"), for spinners. */
    var busy by mutableStateOf<String?>(null)
        private set

    fun clearMessages() {
        error = null
        message = null
    }

    /** Loads a page's list (venues also need the campuses, for their names and the form). */
    fun open(kind: CatalogKind) {
        message = null
        error = null
        load(kind)
        if (kind == CatalogKind.Venues && campuses == null) load(CatalogKind.Campuses)
    }

    fun load(kind: CatalogKind) {
        loading = true
        viewModelScope.launch {
            val failure: String? = when (kind) {
                CatalogKind.Campuses -> when (val r = apiCall { adminCampuses() }) {
                    is Outcome.Ok -> { campuses = r.data; null }
                    is Outcome.Fail -> r.message
                }
                CatalogKind.Organizations -> when (val r = apiCall { adminOrganizations() }) {
                    is Outcome.Ok -> { organizations = r.data; null }
                    is Outcome.Fail -> r.message
                }
                CatalogKind.Venues -> when (val r = apiCall { adminVenues() }) {
                    is Outcome.Ok -> { venues = r.data; null }
                    is Outcome.Fail -> r.message
                }
                CatalogKind.ActivityTypes -> when (val r = apiCall { adminActivityTypes() }) {
                    is Outcome.Ok -> { activityTypes = r.data; null }
                    is Outcome.Fail -> r.message
                }
            }
            if (failure != null) error = failure
            loading = false
        }
    }

    /**
     * Adds ([id] null) or updates one row. [fields] use the website's names (e.g. campus_name,
     * campus_code); the id field is added for updates. [onDone] closes the dialog.
     */
    fun save(kind: CatalogKind, id: Int?, fields: Map<String, Any?>, onDone: () -> Unit) {
        if (busy != null) return
        busy = "save"
        error = null
        message = null
        val action = if (id == null) kind.path else "${kind.path}/update"
        val body = if (id == null) fields else fields + (kind.idField to id)
        viewModelScope.launch {
            when (val r = apiCall { adminAction(action, body) }) {
                is Outcome.Ok -> {
                    message = r.data.message ?: "Saved."
                    onDone()
                    load(kind)
                }
                is Outcome.Fail -> error = r.message
            }
            busy = null
        }
    }

    /** Turns one row on or off (campuses and organizations: active/inactive; venues and types: shown or hidden). */
    fun toggle(kind: CatalogKind, id: Int) {
        if (busy != null) return
        busy = "toggle:$id"
        error = null
        message = null
        viewModelScope.launch {
            when (val r = apiCall { adminAction(kind.toggle, mapOf(kind.idField to id)) }) {
                is Outcome.Ok -> {
                    message = r.data.message ?: "Saved."
                    load(kind)
                }
                is Outcome.Fail -> error = r.message
            }
            busy = null
        }
    }

    /** On sign-out: forget everything. */
    fun reset() {
        campuses = null; organizations = null; venues = null; activityTypes = null
        loading = false; error = null; message = null; busy = null
    }
}
