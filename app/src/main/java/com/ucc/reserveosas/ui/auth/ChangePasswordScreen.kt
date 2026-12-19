package com.ucc.reserveosas.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.session.PasswordRules
import com.ucc.reserveosas.ui.components.BusyButton
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.PasswordField

/**
 * Change password. [forced] = the account has a temporary password (set by OSAS): the user can't
 * leave this screen except by signing out, same as on the website.
 */
@Composable
fun ChangePasswordScreen(
    forced: Boolean,
    busy: Boolean,
    error: String?,
    onSubmit: (current: String, new: String, confirm: String) -> Unit,
    onCancel: () -> Unit,
    onSignOut: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        onSubmit(current, new, confirm)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        ) {
            Text("Change password", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                if (forced) {
                    "Your account has a temporary password. Choose a new one to continue."
                } else {
                    "Changing your password signs you out on your other devices and on the website."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (error != null) MessageBox(error, isError = true)

            PasswordField(
                value = current, onValueChange = { current = it },
                label = if (forced) "Temporary password" else "Current password", enabled = !busy,
            )
            PasswordField(value = new, onValueChange = { new = it }, label = "New password", enabled = !busy)

            // Live checklist, like the website's.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PasswordRules.rules.forEach { rule ->
                    val met = rule.test(new)
                    Row {
                        Text(
                            if (met) "✓" else "○",
                            color = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(22.dp),
                        )
                        Text(
                            rule.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            PasswordField(
                value = confirm, onValueChange = { confirm = it }, label = "Confirm new password",
                enabled = !busy, imeAction = ImeAction.Done, onDone = submit,
            )
            if (confirm.isNotEmpty() && confirm != new) {
                Text("The new passwords do not match.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            BusyButton(
                text = if (busy) "Saving…" else "Change password",
                busy = busy,
                enabled = current.isNotEmpty() && new.isNotEmpty() && confirm.isNotEmpty(),
                onClick = submit,
            )
            OutlinedButton(
                onClick = if (forced) onSignOut else onCancel,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (forced) "Sign out" else "Cancel") }
        }
    }
}
