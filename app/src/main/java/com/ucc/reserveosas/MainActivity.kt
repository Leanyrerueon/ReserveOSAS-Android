package com.ucc.reserveosas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.nav.Navigator
import com.ucc.reserveosas.newrequest.NewRequestViewModel
import com.ucc.reserveosas.requests.RequestsViewModel
import com.ucc.reserveosas.session.SessionState
import com.ucc.reserveosas.session.SessionViewModel
import com.ucc.reserveosas.ui.auth.ChangePasswordScreen
import com.ucc.reserveosas.ui.auth.SignInScreen
import com.ucc.reserveosas.ui.home.HomeScreen
import com.ucc.reserveosas.ui.newrequest.DraftsScreen
import com.ucc.reserveosas.ui.newrequest.NewRequestScreen
import com.ucc.reserveosas.ui.requests.RequestDetailScreen
import com.ucc.reserveosas.ui.requests.RequestListScreen
import com.ucc.reserveosas.ui.theme.ReserveOSASTheme

class MainActivity : ComponentActivity() {
    private val session: SessionViewModel by viewModels()
    private val nav: Navigator by viewModels()
    private val requests: RequestsViewModel by viewModels()
    private val newRequest: NewRequestViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ReserveOSASTheme {
                ReserveApp(session, nav, requests, newRequest)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // No push notifications yet: refresh the user and unread counts whenever the app returns.
        session.refresh()
    }
}

/** Picks the top-level screen from the session state, then from the back stack. */
@Composable
fun ReserveApp(session: SessionViewModel, nav: Navigator, requests: RequestsViewModel, newRequest: NewRequestViewModel) {
    val state by session.state.collectAsState()

    // Signed out: forget the previous user's screens and data.
    LaunchedEffect(state is SessionState.SignedOut) {
        if (state is SessionState.SignedOut) {
            nav.reset()
            requests.reset()
            newRequest.reset()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (val s = state) {
            SessionState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            is SessionState.SignedOut -> SignInScreen(
                busy = session.busy,
                error = session.signInError,
                notice = s.notice,
                onSignIn = session::signIn,
            )

            is SessionState.MustChangePassword -> ChangePasswordScreen(
                forced = true,
                busy = session.busy,
                error = session.passwordError,
                onSubmit = session::changePassword,
                onCancel = {},
                onSignOut = session::signOut,
            )

            is SessionState.SignedIn -> if (session.showChangePassword) {
                BackHandler { session.closeChangePassword() }
                ChangePasswordScreen(
                    forced = false,
                    busy = session.busy,
                    error = session.passwordError,
                    onSubmit = session::changePassword,
                    onCancel = session::closeChangePassword,
                    onSignOut = session::signOut,
                )
            } else {
                BackHandler(enabled = nav.stack.size > 1) { nav.back() }
                val role = s.user.role
                when (val dest = nav.current) {
                    Destination.Home -> HomeScreen(
                        user = s.user,
                        offline = s.offline,
                        busy = session.busy,
                        message = session.homeMessage,
                        onDismissMessage = session::clearHomeMessage,
                        onRetry = { session.refresh(force = true) },
                        onChangePassword = session::openChangePassword,
                        onSignOut = session::signOut,
                        onOpen = nav::open,
                    )

                    Destination.Requests -> RequestListScreen(
                        vm = requests,
                        title = if (role == "osas_staff" || role == "osas_admin") "All requests" else "My requests",
                        showRequester = role != "student_rep" && role != "organizer" && role != "institutional",
                        onBack = { nav.back() },
                        onOpen = { nav.open(Destination.RequestDetail(it.id)) },
                    )

                    is Destination.RequestDetail -> RequestDetailScreen(
                        vm = requests,
                        id = dest.id,
                        onBack = { nav.back() },
                    )

                    is Destination.NewRequest -> NewRequestScreen(
                        vm = newRequest,
                        draftId = dest.draftId,
                        onBack = { nav.back() },
                        onFiled = { result ->
                            requests.markStale()
                            newRequest.markDraftsStale()
                            requests.openDetail(
                                result.request_id,
                                "Request ${result.reference_code ?: ""} was submitted. OSAS will review its documents; you'll get a notification.",
                            )
                            nav.replace(Destination.RequestDetail(result.request_id))
                        },
                    )

                    Destination.Drafts -> DraftsScreen(
                        vm = newRequest,
                        onBack = { nav.back() },
                        onOpen = { nav.open(Destination.NewRequest(it)) },
                        onNew = { nav.replace(Destination.NewRequest(null)) },
                    )
                }
            }
        }
    }
}
