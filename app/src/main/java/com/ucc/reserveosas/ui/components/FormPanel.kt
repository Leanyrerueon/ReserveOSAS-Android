package com.ucc.reserveosas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.ui.theme.webColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/* Phase 2d: the website's form building blocks (activity-form.css), shared by New Request and Reschedule. */

/** .activity-form-panel: white, 1rem corners, 24px padding, a title. */
@Composable
fun FormPanel(title: String?, content: @Composable ColumnScope.() -> Unit) {
    val web = MaterialTheme.webColors
    Surface(
        color = web.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, web.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            if (title != null) Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 10.dp))
            content()
        }
    }
}

/** .form-label above the control, .activity-form-hint under it. */
@Composable
fun LabeledField(label: String, modifier: Modifier = Modifier, hint: String? = null, content: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
        content()
        if (hint != null) FormHint(hint, Modifier.padding(top = 4.dp))
    }
}

@Composable
fun FormHint(text: String, modifier: Modifier = Modifier) {
    Text(text, fontSize = 12.8.sp, color = MaterialTheme.webColors.muted, modifier = modifier)
}

/** .time-range-summary: "8:00 AM – 10:00 AM (2 hours)". */
@Composable
fun TimeRangeSummary(start: String, end: String) {
    val s = runCatching { LocalTime.parse(start) }.getOrNull()
    val e = runCatching { LocalTime.parse(end) }.getOrNull()
    if (s == null || e == null) return
    val f = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    val text = if (!e.isAfter(s)) "End time must be after start time." else {
        val mins = java.time.Duration.between(s, e).toMinutes()
        val h = mins / 60; val m = mins % 60
        "${s.format(f)} – ${e.format(f)} (" + listOfNotNull(
            if (h > 0) "$h hour${if (h == 1L) "" else "s"}" else null,
            if (m > 0) "$m min" else null,
        ).joinToString(" ") + ")"
    }
    Text(text, fontSize = 13.sp, color = if (!e.isAfter(s)) MaterialTheme.webColors.danger else MaterialTheme.webColors.muted)
}

