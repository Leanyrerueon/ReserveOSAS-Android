@file:OptIn(ExperimentalMaterial3Api::class)

package com.ucc.reserveosas.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A read-only field that opens a list to choose from (built on DropdownMenu, which is stable,
 * instead of ExposedDropdownMenuBox, whose API keeps changing).
 */
@Composable
fun <T> DropdownField(
    label: String,
    selectedText: String,
    items: List<T>,
    itemText: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supportingText: String? = null,
    placeholder: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = if (label.isNotBlank()) ({ Text(label) }) else null,   // Blank: the screen shows its own label.
            placeholder = placeholder?.let { { Text(it) } },
            trailingIcon = { Text("▾") },
            supportingText = supportingText?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        // A read-only text field keeps its own clicks, so a clear layer on top opens the list.
        Box(Modifier.matchParentSize().clickable(enabled = enabled && items.isNotEmpty()) { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            items.forEach { item ->
                DropdownMenuItem(text = { Text(itemText(item)) }, onClick = { onSelect(item); expanded = false })
            }
        }
    }
}

private val shownDate = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

/** A date field (YYYY-MM-DD) with the Material date picker, limited to [earliest]..[latest]. */
@Composable
fun DateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    earliest: LocalDate,
    latest: LocalDate,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supportingText: String? = null,
    clearable: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    val parsed = runCatching { LocalDate.parse(value) }.getOrNull()
    Box(modifier) {
        OutlinedTextField(
            value = parsed?.format(shownDate) ?: "",
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = if (label.isNotBlank()) ({ Text(label) }) else null,   // Blank: the screen shows its own label.
            placeholder = { Text("Choose a date") },
            trailingIcon = {
                if (clearable && value.isNotEmpty()) TextButton(onClick = { onChange("") }) { Text("Clear") } else Text("📅")
            },
            supportingText = supportingText?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!(clearable && value.isNotEmpty())) {
            Box(Modifier.matchParentSize().clickable(enabled = enabled) { open = true })
        } else {
            // Leave the Clear button reachable: only the left part opens the picker.
            Row(Modifier.matchParentSize()) {
                Box(Modifier.weight(1f).heightIn(min = 56.dp).clickable(enabled = enabled) { open = true })
                Box(Modifier.weight(0.3f))
            }
        }
    }
    if (open) {
        val toMillis = { d: LocalDate -> d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = parsed?.let(toMillis),
            initialDisplayedMonthMillis = toMillis(parsed ?: earliest),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !d.isBefore(earliest) && !d.isAfter(latest)
                }

                override fun isSelectableYear(year: Int): Boolean = year in earliest.year..latest.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

/** A time (HH:MM, 24-hour) chosen as hour : minute AM/PM in 15-minute steps, like the website. */
@Composable
fun TimeField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val h24 = value.take(2).toIntOrNull()?.coerceIn(0, 23) ?: 8
    val minute = value.drop(3).take(2).toIntOrNull()?.let { (it / 15) * 15 } ?: 0
    val pm = h24 >= 12
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    fun emit(hour12: Int, min: Int, isPm: Boolean) {
        val h = (hour12 % 12) + if (isPm) 12 else 0
        onChange(String.format(Locale.US, "%02d:%02d", h, min))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotBlank()) Text(label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField("Hour", h12.toString(), (1..12).toList(), { it.toString() }, { emit(it, minute, pm) },
                modifier = Modifier.weight(1f), enabled = enabled)
            DropdownField("Min", String.format(Locale.US, "%02d", minute), listOf(0, 15, 30, 45),
                { String.format(Locale.US, "%02d", it) }, { emit(h12, it, pm) },
                modifier = Modifier.weight(1f), enabled = enabled)
            // Labelled like Hour and Min: a labelled field sits a little lower, so all three line up.
            DropdownField("AM/PM", if (pm) "PM" else "AM", listOf("AM", "PM"), { it }, { emit(h12, minute, it == "PM") },
                modifier = Modifier.weight(1f), enabled = enabled)
        }
    }
}
