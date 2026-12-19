package com.ucc.reserveosas.ui.requests

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.model.RequestStats
import com.ucc.reserveosas.model.RequestSummary
import com.ucc.reserveosas.ui.components.Card
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Phase 2c: pieces of the website's request pages (activities.css, components.css) shared by the
 * requests list and the request details.
 */

/** .act-date: a calendar leaf with the month on a green strip, the day under it (and the year on the large one). */
@Composable
fun DateBlock(date: String?, large: Boolean = false, modifier: Modifier = Modifier) {
    val web = MaterialTheme.webColors
    val d = runCatching { LocalDate.parse(date?.take(10)) }.getOrNull()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(if (large) 78.dp else 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, web.border, RoundedCornerShape(12.dp))
            .background(web.card),
    ) {
        Text(
            d?.format(DateTimeFormatter.ofPattern("MMM", Locale.US))?.uppercase() ?: "—",
            color = Color.White,
            fontSize = if (large) 13.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(web.activeGreen).padding(vertical = if (large) 5.dp else 3.dp),
        )
        Text(
            d?.dayOfMonth?.toString() ?: "",
            fontSize = if (large) 30.sp else 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = if (large) 8.dp else 4.dp, bottom = if (large) 2.dp else 6.dp),
        )
        if (large && d != null) {
            Text(d.year.toString(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = web.muted, modifier = Modifier.padding(bottom = 6.dp))
        }
    }
}

/** .ref-chip: the reference code in a small monospace box. */
@Composable
fun RefChip(code: String?) {
    val web = MaterialTheme.webColors
    Surface(color = web.card, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, web.border)) {
        Text(
            code ?: "",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = web.muted,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** .section-title-pending (amber) / .section-title-active (green): a tinted heading strip. */
@Composable
fun SectionPill(text: String, pending: Boolean, modifier: Modifier = Modifier) {
    val web = MaterialTheme.webColors
    val (bg, fg) = when {
        pending && web.isDark -> Color(0x2EFBBF24) to Color(0xFFFBBF24)
        pending -> Color(0x24B45309) to Color(0xFFB45309)
        else -> web.activeLight to web.activeText
    }
    Text(
        text,
        color = fg,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/**
 * .act-stats: Total / Upcoming / Pending review / Awaiting signatures / Approved, two per row on a
 * phone (the odd last one spans the row). Tapping one filters the list; the picked one is outlined.
 */
@Composable
fun StatTiles(stats: RequestStats?, group: String?, hasFilters: Boolean, onGroup: (String?) -> Unit) {
    val tiles = listOf(
        Triple(null, stats?.total ?: 0, if (hasFilters) "Matching requests" else "Total requests"),
        Triple("upcoming", stats?.upcoming ?: 0, "Upcoming activities"),
        Triple("pending", stats?.pending ?: 0, "Requests pending review"),
        Triple("signing", stats?.signing ?: 0, "Awaiting signatures"),
        Triple("approved", stats?.approved ?: 0, "Approved activities"),
    )
    val web = MaterialTheme.webColors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                row.forEach { (key, value, label) ->
                    val selected = group == key
                    val valueColor = when (key) {
                        "pending", "signing" -> Color(0xFFB7791F)
                        "approved" -> web.activeText
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        color = if (selected) web.activeLight else web.card,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) web.activeGreen else web.border),
                        modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).clickable { onGroup(key) },
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(value.toString(), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
                            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = web.muted)
                        }
                    }
                }
            }
        }
    }
}

/**
 * .act-row: one request in the searchable list. Date leaf, title, reference, then Type / Time /
 * Venue (and who submitted it), and the badges. Past activities are dimmed.
 */
@Composable
fun ActivityRow(r: RequestSummary, showSubmitter: Boolean, showCampus: Boolean, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    val last = (r.end_date ?: r.activity_date)?.take(10)
    val isPast = last != null && last < LocalDate.now().toString()
    Card(Modifier.fillMaxWidth().alpha(if (isPast) 0.8f else 1f).clickable(onClick = onClick)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            DateBlock(r.activity_date)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.title ?: "(no title)", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(r.reference_code ?: "", style = MaterialTheme.typography.bodySmall, color = web.muted)
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InfoLine("Type", r.type)
                    InfoLine("Time", RequestFormat.timeRange(r.start_time, r.end_time))
                    InfoLine("Venue", listOfNotNull(r.venue, r.campus_name?.takeIf { showCampus }).joinToString(" · "))
                    if (showSubmitter && r.submitted_by_name != null) {
                        InfoLine("Submitted by", listOfNotNull(r.submitted_by_name, r.organization).joinToString(" · "))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                    StatusBadge(r.status, r.status_label)
                    if (r.status == "pre_approved" && r.signature_due_date != null) {
                        Badge("Signed form due ${RequestFormat.shortDate(r.signature_due_date)}", Tone.Pending)
                    }
                    if (r.has_pending_reschedule == true) Badge("Reschedule pending", Tone.Pending)
                }
            }
        }
    }
}

/** .act-info: a small capitalised label and its value. */
@Composable
private fun InfoLine(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            color = MaterialTheme.webColors.muted,
            modifier = Modifier.width(84.dp).padding(top = 1.dp),
        )
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** .req-tabs: underlined page tabs ("Open requests 3" / "All requests"). */
@Composable
fun PageTabs(
    tabs: List<Pair<String, Int?>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Lets the tabs scroll sideways when they don't fit (three tabs on a narrow phone). */
    scrollable: Boolean = false,
) {
    val web = MaterialTheme.webColors
    Column(modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = if (scrollable) Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier,
        ) {
            tabs.forEachIndexed { i, (label, count) ->
                val active = i == selected
                // Only as wide as its label: the underline below fills the tab, not the row.
                Column(Modifier.width(IntrinsicSize.Max).clickable { onSelect(i) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (active) web.activeText else web.muted)
                        if (count != null) {
                            Text(
                                count.toString(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else web.muted,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) web.activeGreen else web.border).padding(horizontal = 8.dp, vertical = 1.dp),
                            )
                        }
                    }
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth().height(2.dp).background(if (active) web.activeGreen else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(color = web.border)
    }
}
