package com.ucc.reserveosas.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** The Terms of Agreement, used until the server sends its own (form-options `rules.terms`). */
object DefaultTerms {
    const val TITLE = "Terms of Agreement for Uploaded Documents"
    val ITEMS = listOf(
        "Every file I upload is a true, complete and unaltered scanned copy of the original document.",
        "I am authorized by my organization or class, and its adviser, to submit this request and these documents.",
        "The signatures on the documents are genuine and were made by the persons named. Falsified or tampered documents may lead to the request being declined or revoked, and to disciplinary action under university policy.",
        "I consent to OSAS collecting, storing and processing the information and documents I submit for reviewing, approving, recording and reporting student activities, in line with the Data Privacy Act of 2012 (RA 10173).",
        "I will keep the original signed documents and present them to OSAS when asked.",
    )
}

/** The terms as a bullet list and the "I agree" checkbox (agree_terms=1). */
@Composable
fun TermsBlock(terms: List<String>?, checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Column {
        (terms?.takeIf { it.isNotEmpty() } ?: DefaultTerms.ITEMS).forEach { t ->
            Row {
                Text("•  ", style = MaterialTheme.typography.bodySmall)
                Text(t, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable(enabled = enabled) { onCheckedChange(!checked) },
        ) {
            Checkbox(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
            Text("I have read and agree to the Terms of Agreement.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
