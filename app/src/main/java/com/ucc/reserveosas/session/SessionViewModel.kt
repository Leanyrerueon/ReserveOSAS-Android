package com.ucc.reserveosas.session

import android.app.Application
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.ChangePasswordBody
import com.ucc.reserveosas.model.LoginBody
import com.ucc.reserveosas.model.User
import com.ucc.reserveosas.push.Push
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Where the app is: which top-level screen to show. */
sealed interface SessionState {
    /** Checking the saved sign-in on start. */
    data object Loading : SessionState

    /** Sign-in screen; [notice] explains why (signed out, sign-in expired...). */
    data class SignedOut(val notice: String? = null) : SessionState

    /** Temporary password: the user must change it before anything else (API: 403 password_change_required). */
    data class MustChangePassword(val user: User) : SessionState

    /** Home. [offline] = the server couldn't be reached, so this is the last saved user. */
    data class SignedIn(val user: User, val offline: Boolean = false) : SessionState
}

/**
 * The sign-in for the whole app: sign in, stay signed in, refresh on resume, change password,
 * sign out. One instance per activity (MainActivity `by viewModels()`), so it survives rotation.
 */
class SessionViewModel(app: Application) : AndroidViewModel(app) {
    private val store = TokenStore(app)

    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    // Form state read by the screens (Compose state, so they redraw on change).
    var busy by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)
        private set
    var passwordError by mutableStateOf<String?>(null)
        private set
    /** One-time message on Home, e.g. after a password change. */
    var homeMessage by mutableStateOf<String?>(null)
        private set
    /** Change password opened from Home (the forced one is SessionState.MustChangePassword). */
    var showChangePassword by mutableStateOf(false)
        private set

    private var refreshing = false
    private var lastRefresh = 0L

    init {
        // Any screen's call that finds the token dead (401) brings the app back to sign-in.
        Api.onSessionEnded = { message ->
            viewModelScope.launch {
                if (_state.value !is SessionState.SignedOut) endSession(message)
            }
        }
        viewModelScope.launch { restore() }
    }

    override fun onCleared() {
        Api.onSessionEnded = null
        super.onCleared()
    }

    /** App start: use the saved token if there is one, and check it with GET me. */
    private suspend fun restore() {
        val saved = store.load()
        if (saved == null) {
            _state.value = SessionState.SignedOut()
            return
        }
        Api.token = saved.token
        when (val r = apiCall { me() }) {
            is Outcome.Ok -> {
                lastRefresh = SystemClock.elapsedRealtime()
                store.saveUser(r.data)
                show(r.data)
                registerPush()
            }
            is Outcome.Fail -> when {
                r.sessionEnded -> endSession(r.message)
                saved.user != null -> show(saved.user, offline = true)
                else -> _state.value = SessionState.SignedOut(r.message)   // Token kept: next start retries.
            }
        }
    }

    /**
     * Called when the app comes back to the front: refreshes the user and the unread counts
     * (there are no push notifications yet). At most every 30 seconds unless [force].
     */
    fun refresh(force: Boolean = false) {
        val current = _state.value
        if (current !is SessionState.SignedIn && current !is SessionState.MustChangePassword) return
        if (refreshing) return
        if (!force && SystemClock.elapsedRealtime() - lastRefresh < 30_000) return
        refreshing = true
        viewModelScope.launch {
            try {
                when (val r = apiCall { me() }) {
                    is Outcome.Ok -> {
                        lastRefresh = SystemClock.elapsedRealtime()
                        if (_state.value !is SessionState.SignedOut) {   // Not signed out meanwhile.
                            store.saveUser(r.data)
                            show(r.data)
                        }
                    }
                    is Outcome.Fail -> when {
                        r.sessionEnded -> endSession(r.message)
                        else -> (_state.value as? SessionState.SignedIn)?.let {
                            _state.value = it.copy(offline = true)
                        }
                    }
                }
            } finally {
                refreshing = false
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (busy) return
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            signInError = "Email and password are required."
            return
        }
        busy = true
        signInError = null
        viewModelScope.launch {
            try {
                when (val r = apiCall { login(LoginBody(cleanEmail, password, deviceName())) }) {
                    is Outcome.Ok -> {
                        val user = r.data.user.copy(
                            must_change_password = r.data.must_change_password || r.data.user.must_change_password
                        )
                        Api.token = r.data.token
                        store.save(r.data.token, user)
                        lastRefresh = SystemClock.elapsedRealtime()
                        show(user)
                        refresh(force = true)   // Picks up the unread counts (only GET me has them).
                        registerPush()
                    }
                    is Outcome.Fail -> signInError = r.message
                }
            } finally {
                busy = false
            }
        }
    }

    fun openChangePassword() {
        passwordError = null
        showChangePassword = true
    }

    fun closeChangePassword() {
        passwordError = null
        showChangePassword = false
    }

    /** Checks the form like the website does, then calls auth/change-password. */
    fun changePassword(current: String, new: String, confirm: String) {
        if (busy) return
        val localError = when {
            current.isEmpty() -> "Enter your current password."
            PasswordRules.error(new) != null -> PasswordRules.error(new)
            new != confirm -> "The new passwords do not match."
            new == current -> "New password must be different from your current password."
            else -> null
        }
        if (localError != null) {
            passwordError = localError
            return
        }
        val user = when (val s = _state.value) {
            is SessionState.SignedIn -> s.user
            is SessionState.MustChangePassword -> s.user
            else -> return
        }
        busy = true
        passwordError = null
        viewModelScope.launch {
            try {
                when (val r = apiCall { changePassword(ChangePasswordBody(current, new)) }) {
                    is Outcome.Ok -> {
                        // Every other device is now signed out; this one continues with the new token.
                        val updated = user.copy(must_change_password = false)
                        Api.token = r.data.token
                        store.save(r.data.token, updated)
                        showChangePassword = false
                        homeMessage = "Password changed. You were signed out on your other devices."
                        show(updated)
                        refresh(force = true)
                        registerPush()   // The new sign-in token: the server ties the phone to it.
                    }
                    is Outcome.Fail -> {
                        if (r.sessionEnded) endSession(r.message) else passwordError = r.message
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    /** Push notifications (screen 10): tell the server this phone's token. Quiet; push is optional. */
    private fun registerPush() {
        viewModelScope.launch {
            runCatching { Push.register(getApplication<Application>(), deviceName()) }
        }
    }

    /** The user changed on the profile screen: show it everywhere and keep it for the next start. */
    fun replaceUser(user: User) {
        val s = _state.value as? SessionState.SignedIn ?: return
        val merged = user.copy(
            unread_notifications = user.unread_notifications ?: s.user.unread_notifications,
            unread_notices = user.unread_notices ?: s.user.unread_notices,
        )
        _state.value = s.copy(user = merged)
        viewModelScope.launch { store.saveUser(merged) }
    }

    /** New unread counts from the notification screens, so the Home badges match right away. */
    fun updateUnread(notifications: Int? = null, notices: Int? = null) {
        val s = _state.value as? SessionState.SignedIn ?: return
        val u = s.user
        val updated = u.copy(
            unread_notifications = notifications ?: u.unread_notifications,
            unread_notices = notices ?: u.unread_notices,
        )
        if (updated != u) _state.value = s.copy(user = updated)
    }

    fun clearHomeMessage() {
        homeMessage = null
    }

    /** Ends the token on the server (if reachable) and forgets it on the phone either way. */
    fun signOut() {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                // This phone stops getting this user's pushes, while the token still works.
                withTimeoutOrNull(5_000) { Push.unregister(getApplication<Application>()) }
                withTimeoutOrNull(10_000) { apiCall { logout() } }
                endSession("You have signed out.")
            } finally {
                busy = false
            }
        }
    }

    private suspend fun endSession(notice: String?) {
        Api.token = null
        store.clear()
        showChangePassword = false
        passwordError = null
        homeMessage = null
        _state.value = SessionState.SignedOut(notice)
    }

    private fun show(user: User, offline: Boolean = false) {
        _state.value = if (user.must_change_password) {
            SessionState.MustChangePassword(user)
        } else {
            SessionState.SignedIn(user, offline)
        }
    }

    /** Shown to the user later in their list of signed-in devices, e.g. "Samsung SM-A155F (Android app)". */
    private fun deviceName(): String {
        val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
        return "$model (Android app)".take(100)
    }
}
