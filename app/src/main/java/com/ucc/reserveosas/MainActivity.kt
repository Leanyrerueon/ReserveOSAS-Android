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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ucc.reserveosas.session.SessionState
import com.ucc.reserveosas.session.SessionViewModel
import com.ucc.reserveosas.ui.auth.ChangePasswordScreen
import com.ucc.reserveosas.ui.auth.SignInScreen
import com.ucc.reserveosas.ui.home.HomeScreen
import com.ucc.reserveosas.ui.theme.ReserveOSASTheme

class MainActivity : ComponentActivity() {
    private val session: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ReserveOSASTheme {
                ReserveApp(session)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // No push notifications yet: refresh the user and unread counts whenever the app returns.
        session.refresh()
    }
}

/** Picks the top-level screen from the session state. */
@Composable
fun ReserveApp(session: SessionViewModel) {
    val state by session.state.collectAsState()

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
                HomeScreen(
                    user = s.user,
                    offline = s.offline,
                    busy = session.busy,
                    message = session.homeMessage,
                    onDismissMessage = session::clearHomeMessage,
                    onRetry = { session.refresh(force = true) },
                    onChangePassword = session::openChangePassword,
                    onSignOut = session::signOut,
                )
            }
        }
    }
}
