package com.ucc.reserveosas.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.KeyLabel
import com.ucc.reserveosas.ui.components.DropdownField

/**
 * Asks for a reason from a fixed list plus details, as the website's review forms do.
 * Choosing [otherReason] ("Others") makes the details required.
 */
@Composable
fun ReasonDialog(
    title: String,
    text: String,
    reasons: List<String>,
    otherReason: String,
    detailsMax: Int,
    confirmLabel: String,
    onConfirm: (reason: String, details: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    val ready = reason.isNotBlank() && (reason != otherReason || details.isNotBlank())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                DropdownField(
                    label = "Reason",
                    selectedText = reason,
                    items = reasons,
                    itemText = { it },
                    onSelect = { reason = it },
                    placeholder = "Choose a reason",
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(detailsMax) },
                    label = { Text(if (reason == otherReason) "Details (required)" else "Details (optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(reason, details) }, enabled = ready) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** OSAS cancels an activity: a category (calamity, government order…) and a written reason. */
@Composable
fun CancelActivityDialog(
    categories: List<KeyLabel>,
    onConfirm: (category: String, reason: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Cancel this activity?",
    text: String = "The requester is notified (in the app and by email) and the venue is freed. This can't be undone.",
    confirmLabel: String = "Cancel activity",
) {
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                DropdownField(
                    label = "Category",
                    selectedText = categories.firstOrNull { it.key == category }?.label ?: "",
                    items = categories,
                    itemText = { it.label ?: it.key },
                    onSelect = { category = it.key },
                    placeholder = "Choose a category",
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(500) },
                    label = { Text("Reason (shown to the requester)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { category?.let { onConfirm(it, reason) } },
                enabled = category != null && reason.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep it") } },
    )
}
