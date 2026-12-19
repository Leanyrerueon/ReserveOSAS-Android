package com.ucc.reserveosas.ui.newrequest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import com.ucc.reserveosas.ui.components.Button
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.DraftSummary
import com.ucc.reserveosas.newrequest.NewRequestViewModel
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.RequestFormat

/** Drafts (GET drafts): the same drafts as the website's, opened in the New Request form. */
@Composable
fun DraftsScreen(vm: NewRequestViewModel, onBack: () -> Unit, onOpen: (Int) -> Unit, onNew: () -> Unit) {
    LaunchedEffect(Unit) { vm.openDrafts() }
    var confirmDelete by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Drafts", onBack)
        vm.draftsError?.let { MessageBox(it, isError = true, modifier = Modifier.padding(horizontal = 16.dp)) }
        when {
            vm.draftsLoading && vm.drafts.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            vm.drafts.isEmpty() -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            ) {
                Text(
                    "No drafts. Use \"Save as draft\" on a new request to finish it later.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onNew) { Text("New request") }
                if (vm.draftsError != null) OutlinedButton(onClick = vm::loadDrafts) { Text("Try again") }
            }
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Text(
                        "${vm.drafts.size} of ${vm.draftsMax} drafts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(vm.drafts, key = { it.id }) { d ->
                    DraftCard(d, deleting = vm.deletingDraftId == d.id, onOpen = { onOpen(d.id) }, onDelete = { confirmDelete = d.id })
                }
            }
        }
    }

    confirmDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this draft?") },
            text = { Text("Its saved fields and PDFs are removed, here and on the website. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirmDelete = null; vm.deleteDraft(id) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DraftCard(d: DraftSummary, deleting: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(enabled = !deleting, onClick = onOpen),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    d.title?.takeIf { it.isNotBlank() } ?: "(untitled draft)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val docs = d.documents.orEmpty().size
                Text(
                    "Saved ${RequestFormat.timestamp(d.updated_at)} · $docs PDF${if (docs == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (deleting) {
                CircularProgressIndicator(Modifier.size(20.dp).padding(end = 12.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
