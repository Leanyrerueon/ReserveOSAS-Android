package com.ucc.reserveosas.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.PasswordField

@Composable
fun SignInScreen(
    busy: Boolean,
    error: String?,
    notice: String?,
    onSignIn: (email: String, password: String) -> Unit,
    onScanQr: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }   // Not saved in the instance state on purpose.
    val focus = LocalFocusManager.current
    val uri = LocalUriHandler.current

    val submit = {
        focus.clearFocus()
        onSignIn(email, password)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                "ReserveOSAS",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Office of Student Affairs and Services\nUniversity of Caloocan City",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text("Sign in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

            if (error != null) {
                MessageBox(error, isError = true)
            } else if (notice != null) {
                MessageBox(notice, isError = false)
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = "Password",
                enabled = !busy,
                imeAction = ImeAction.Done,
                onDone = submit,
            )
            BusyButton(
                text = if (busy) "Signing in…" else "Sign in",
                busy = busy,
                enabled = email.isNotBlank() && password.isNotEmpty(),
                onClick = submit,
            )

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                // No API for these yet: they open the website's own pages.
                TextButton(onClick = { uri.openUri(Api.WEB_URL + "forgot-password") }) { Text("Forgot password?") }
                TextButton(onClick = { uri.openUri(Api.WEB_URL + "register") }) { Text("Create an account") }
            }

            // Guards and custodians check activity QR codes without an account.
            OutlinedButton(onClick = onScanQr, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Text("Check an activity QR code")
            }
        }
    }
}
