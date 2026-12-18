package com.ucc.reserveosas.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.User
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.ui.components.MessageBox

@Composable
fun HomeScreen(
    user: User,
    offline: Boolean,
    busy: Boolean,
    message: String?,
    onDismissMessage: () -> Unit,
    onRetry: () -> Unit,
    onChangePassword: () -> Unit,
    onSignOut: () -> Unit,
    onOpen: (Destination) -> Unit,
    /** More badges by item title (e.g. OSAS queue counts). */
    extraBadges: Map<String, Int> = emptyMap(),
) {
    var confirmSignOut by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        ) {
            UserHeader(user)

            if (offline) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
                        Text(
                            "Can't reach the server. Showing your saved details.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                        )
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                }
            }
            if (message != null) MessageBox(message, isError = false, onDismiss = onDismissMessage)

            HomeMenu.sectionsFor(user.role).forEach { section ->
                Text(
                    section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    section.items.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider()
                        MenuRow(item, badge = extraBadges[item.title] ?: badgeFor(item, user)) { item.opens?.let(onOpen) }
                    }
                }
            }

            Text(
                "Account",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedButton(onClick = onChangePassword, enabled = !busy && !offline, modifier = Modifier.fillMaxWidth()) {
                Text("Change password")
            }
            OutlinedButton(onClick = { confirmSignOut = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (busy) "Signing out…" else "Sign out")
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You'll need your email and password to sign in again on this phone.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun UserHeader(user: User) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ReserveOSAS", style = MaterialTheme.typography.labelLarge)
            Text(
                "Hello, ${user.first_name?.takeIf { it.isNotBlank() } ?: user.full_name}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                listOfNotNull(user.role_label, user.campus_name).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(user.email, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MenuRow(item: HomeItem, badge: Int, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.opens != null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge > 0) {
            Surface(
                color = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Text(
                    if (badge > 99) "99+" else badge.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        if (item.opens != null) {
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
        } else if (item.screen != null) {
            Text(
                "Soon",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** Unread counts from GET me (refreshed whenever the app comes back to the front). */
private fun badgeFor(item: HomeItem, user: User): Int = when (item.title) {
    "Notifications" -> user.unread_notifications ?: 0
    "Updates & notices" -> user.unread_notices ?: 0
    else -> 0
}
