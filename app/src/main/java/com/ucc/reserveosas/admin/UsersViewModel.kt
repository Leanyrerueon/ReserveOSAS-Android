package com.ucc.reserveosas.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.AdminResult
import com.ucc.reserveosas.model.AdminUser
import com.ucc.reserveosas.model.KeyLabel
import com.ucc.reserveosas.model.UserBody
import com.ucc.reserveosas.model.UserIdBody
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Screen 8b: the Super Admin's User Management (website's admin users page): search and filters,
 * add, edit, activate/deactivate, reset password. A temporary password is shown once ([tempPassword]).
 */
class UsersViewModel : ViewModel() {

    // ---------- List ----------
    var items by mutableStateOf<List<AdminUser>>(emptyList())
        private set
    var roles by mutableStateOf<List<KeyLabel>>(DEFAULT_ROLES)
        private set
    var total by mutableStateOf(0)
        private set
    var query by mutableStateOf("")
        private set
    /** Role key, or null = every role. */
    var roleFilter by mutableStateOf<String?>(null)
        private set
    /** "" = every campus, "0" = no campus, or a campus id. */
    var campusFilter by mutableStateOf("")
        private set
    /** "active", "inactive" or null = both. */
    var statusFilter by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var listError by mutableStateOf<String?>(null)
        private set
    /** The website's pager (25 a page): [page] of [totalPages], [perPage] for "Showing a–b of n". */
    var page by mutableStateOf(0)
        private set
    var totalPages by mutableStateOf(1)
        private set
    private var perPage = 25
    private var loaded = false
    private var stale = false
    private var listJob: Job? = null
    private var searchJob: Job? = null

    val hasMore: Boolean get() = page < totalPages

    fun openList() {
        if (!loaded || stale) reload()
    }

    fun reload() = goToPage(1)

    /** Shows page [p] of the list (the website's ‹ Prev 1 2 3 Next ›). */
    fun goToPage(p: Int) {
        listJob?.cancel()
        searchJob?.cancel()
        stale = false
        listJob = viewModelScope.launch {
            loading = true
            listError = null
            when (val r = fetch(p)) {
                is Outcome.Ok -> {
                    items = r.data.items.orEmpty()
                    page = r.data.page
                    totalPages = r.data.total_pages
                    total = r.data.total
                    perPage = r.data.per_page.takeIf { it > 0 } ?: perPage
                    r.data.roles?.takeIf { it.isNotEmpty() }?.let { roles = it }
                    loaded = true
                }
                is Outcome.Fail -> listError = r.message
            }
            loading = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || !hasMore || listError != null) return
        loadingMore = true
        listJob = viewModelScope.launch {
            when (val r = fetch(page + 1)) {
                is Outcome.Ok -> {
                    val seen = items.map { it.id }.toSet()
                    items = items + r.data.items.orEmpty().filter { it.id !in seen }
                    page = r.data.page
                    totalPages = r.data.total_pages
                    total = r.data.total
                }
                is Outcome.Fail -> listError = r.message
            }
            loadingMore = false
        }
    }

    /** "Showing 1–25 of 40 users", or "0 users". */
    val countText: String
        get() = if (total > 0) {
            val from = (page - 1) * perPage + 1
            "Showing $from–${minOf(from + items.size - 1, total)} of $total users"
        } else "0 users"

    val filtersOn: Boolean get() = query.isNotBlank() || roleFilter != null || campusFilter.isNotEmpty() || statusFilter != null

    fun clearFilters() {
        query = ""; roleFilter = null; campusFilter = ""; statusFilter = null
        reload()
    }

    private suspend fun fetch(p: Int) = apiCall {
        adminUsers(query.trim().ifEmpty { null }, roleFilter, campusFilter.ifEmpty { null }, statusFilter, p)
    }

    fun setSearch(value: String) {
        query = value
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            reload()
        }
    }

    // Not named setRole/setStatus: `var role` already has a JVM setter setRole(String), which would clash.
    fun filterByRole(value: String?) { roleFilter = value; reload() }
    fun filterByCampus(value: String) { campusFilter = value; reload() }
    fun filterByStatus(value: String?) { statusFilter = value; reload() }

    fun roleLabel(key: String): String = roles.firstOrNull { it.key == key }?.label ?: key

    // ---------- Messages ----------
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** A temporary password to show once: the account's email and the password. */
    var tempPassword by mutableStateOf<Pair<String, String>?>(null)
        private set

    fun clearMessages() {
        message = null
        error = null
    }

    fun dismissTempPassword() {
        tempPassword = null
    }

    // ---------- Add / edit ----------
    /** The account being edited (null with [editingNew] = adding one). */
    var editing by mutableStateOf<AdminUser?>(null)
        private set
    var editingNew by mutableStateOf(false)
        private set
    var firstName by mutableStateOf("")
    var middleName by mutableStateOf("")
    var lastName by mutableStateOf("")
    var email by mutableStateOf("")
    var role by mutableStateOf("student_rep")
    var campusId by mutableStateOf<Int?>(null)
    var saving by mutableStateOf<String?>(null)
        private set
    private var editKey: String? = null

    /** Campus is required for every role except faculty adviser and Super Admin (website rule). */
    val campusRequired: Boolean get() = role in CAMPUS_REQUIRED

    /** Opens the form for [user], or an empty one when null. Kept on rotation. */
    fun openForm(user: AdminUser?) {
        val key = user?.id?.toString() ?: "new"
        if (editKey == key) return
        editKey = key
        editing = user
        editingNew = user == null
        firstName = user?.first_name ?: user?.full_name.orEmpty()
        middleName = user?.middle_name.orEmpty()
        lastName = user?.last_name.orEmpty()
        email = user?.email.orEmpty()
        role = user?.role ?: "student_rep"
        campusId = user?.campus_id
        error = null
        message = null
    }

    /** Finds a listed account by id (the form is opened from the list). */
    fun userById(id: Int): AdminUser? = items.firstOrNull { it.id == id } ?: editing?.takeIf { it.id == id }

    /** Saves the form; [onDone] closes it. */
    fun save(onDone: () -> Unit) {
        if (saving != null) return
        error = when {
            firstName.isBlank() || lastName.isBlank() -> "First name and last name are required."
            email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "A valid email address is required."
            campusRequired && campusId == null -> "Admins, students, organizers and institutional accounts must be assigned to a campus."
            else -> null
        }
        if (error != null) return
        val body = UserBody(
            user_id = editing?.id,
            first_name = firstName.trim(),
            middle_name = middleName.trim(),
            last_name = lastName.trim(),
            email = email.trim(),
            role = role,
            campus_id = campusId,
        )
        val creating = editingNew
        saving = "save"
        viewModelScope.launch {
            val r = if (creating) apiCall { createUser(body) } else apiCall { updateUser(body) }
            when (r) {
                is Outcome.Ok -> {
                    showResult(r.data, body.email, if (creating) "Account created." else "Account updated.")
                    editKey = null
                    stale = true
                    onDone()
                }
                is Outcome.Fail -> error = r.message
            }
            saving = null
        }
    }

    /** Activates or deactivates the open account. */
    fun toggleActive(onDone: () -> Unit) = act("toggle", onDone) { id -> apiCall { toggleUserActive(UserIdBody(id)) } }

    /** Gives the open account a new temporary password (shown once). */
    fun resetPassword(onDone: () -> Unit) = act("reset", onDone) { id -> apiCall { resetUserPassword(UserIdBody(id)) } }

    private fun act(name: String, onDone: () -> Unit, call: suspend (Int) -> Outcome<AdminResult>) {
        val user = editing ?: return
        if (saving != null) return
        saving = name
        error = null
        viewModelScope.launch {
            when (val r = call(user.id)) {
                is Outcome.Ok -> {
                    showResult(r.data, user.email, "Saved.")
                    editKey = null
                    stale = true
                    onDone()
                }
                is Outcome.Fail -> error = r.message
            }
            saving = null
        }
    }

    /** The card a list button (Reset Password / Deactivate / Activate) is working on. */
    var actingId by mutableStateOf<Int?>(null)
        private set

    /** The card buttons, as on the website: act on [user] straight from the list. */
    fun toggleActive(user: AdminUser) = actOn(user) { apiCall { toggleUserActive(UserIdBody(user.id)) } }
    fun resetPassword(user: AdminUser) = actOn(user) { apiCall { resetUserPassword(UserIdBody(user.id)) } }

    private fun actOn(user: AdminUser, call: suspend () -> Outcome<AdminResult>) {
        if (actingId != null) return
        actingId = user.id
        message = null
        listError = null
        editingNew = false
        viewModelScope.launch {
            when (val r = call()) {
                is Outcome.Ok -> {
                    showResult(r.data, user.email, "Saved.")
                    goToPage(page.coerceAtLeast(1))
                }
                is Outcome.Fail -> listError = r.message
            }
            actingId = null
        }
    }

    /** The website's message, without the password in it: the password goes to its own dialog. */
    private fun showResult(r: AdminResult, forEmail: String, fallback: String) {
        val pw = r.temporary_password
        if (pw != null) {
            tempPassword = forEmail to pw
            message = if (editingNew) "Account created for $forEmail." else "A new temporary password was made for $forEmail."
        } else {
            message = r.message ?: fallback
        }
    }

    /** On sign-out: forget everything (temporary passwords included). */
    fun reset() {
        listJob?.cancel(); searchJob?.cancel()
        items = emptyList(); total = 0; query = ""; roleFilter = null; campusFilter = ""; statusFilter = null
        loading = false; loadingMore = false; listError = null; page = 0; totalPages = 1; perPage = 25; loaded = false; stale = false; actingId = null
        message = null; error = null; tempPassword = null
        editing = null; editingNew = false; editKey = null; saving = null
    }

    companion object {
        private val CAMPUS_REQUIRED = setOf("student_rep", "organizer", "institutional", "osas_staff")
        private val DEFAULT_ROLES = listOf(
            KeyLabel("student_rep", "Student Representative"),
            KeyLabel("faculty_adviser", "Faculty Adviser"),
            KeyLabel("organizer", "Organizer"),
            KeyLabel("institutional", "Institutional"),
            KeyLabel("osas_staff", "Admin (OSAS)"),
            KeyLabel("osas_admin", "Super Admin"),
        )
    }
}
