@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.requests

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.ucc.reserveosas.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.RequestSummary
import com.ucc.reserveosas.requests.RequestsViewModel
import com.ucc.reserveosas.ui.components.ScreenHeader

/**
 * Screen 2a: requests list. [title] depends on the role ("My requests" / "Requests").
 * [showRequester] adds who filed each request (advisers and OSAS see other people's requests).
 */
@Composable
fun RequestListScreen(
    vm: RequestsViewModel,
    title: String,
    showRequester: Boolean,
    onBack: () -> Unit,
    onOpen: (RequestSummary) -> Unit,
) {
    LaunchedEffect(Unit) { vm.openList() }
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader(title, onBack)

        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::setSearch,
            placeholder = { Text("Search title, reference, venue…") },
            singleLine = true,
            trailingIcon = {
                if (vm.query.isNotEmpty()) TextButton(onClick = { vm.setSearch("") }) { Text("Clear") }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.reload() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                FilterChip(selected = vm.status == null, onClick = { vm.setStatusFilter(null) }, label = { Text("All") })
            }
            items(RequestFormat.statuses) { (key, label) ->
                FilterChip(selected = vm.status == key, onClick = { vm.setStatusFilter(key) }, label = { Text(label) })
            }
        }

        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = { vm.reload(pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                vm.loading && vm.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                // Scrollable, so pull-to-refresh also works on these messages.
                vm.listError != null && vm.items.isEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    CenteredMessage(vm.listError!!, "Try again") { vm.reload() }
                }
                vm.items.isEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    CenteredMessage(
                        if (vm.query.isBlank() && vm.status == null) "No requests yet." else "No requests match your search.",
                        null, null,
                    )
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Text(
                            "${vm.total} request${if (vm.total == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(vm.items, key = { it.id }) { r -> RequestCard(r, showRequester) { onOpen(r) } }
                    item {
                        when {
                            vm.listError != null -> CenteredMessage(vm.listError!!, "Try again") { vm.loadMore() }
                            vm.hasMore -> {
                                LaunchedEffect(vm.items.size) { vm.loadMore() }
                                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestCard(r: RequestSummary, showRequester: Boolean, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    r.reference_code ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(r.status, r.status_label)
            }
            Text(
                r.title ?: "(no title)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(RequestFormat.dateRange(r.activity_date, r.end_date), RequestFormat.timeRange(r.start_time, r.end_time))
                    .filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                listOfNotNull(r.venue, r.type).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val who = if (showRequester) listOfNotNull(r.organization, r.submitted_by_name?.let { "by $it" }) else listOfNotNull(r.organization)
            if (who.isNotEmpty()) {
                Text(
                    who.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (r.has_pending_reschedule == true) Badge("Reschedule pending", Tone.Pending)
        }
    }
}

@Composable
private fun CenteredMessage(text: String, button: String?, onClick: (() -> Unit)?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(32.dp),
    ) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (button != null && onClick != null) OutlinedButton(onClick = onClick) { Text(button) }
    }
}
