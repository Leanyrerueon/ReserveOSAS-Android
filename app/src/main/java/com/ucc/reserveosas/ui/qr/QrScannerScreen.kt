package com.ucc.reserveosas.ui.qr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.ucc.reserveosas.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.ucc.reserveosas.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.model.QrResult
import com.ucc.reserveosas.qr.QrViewModel
import com.ucc.reserveosas.ui.components.ScreenHeader
import com.ucc.reserveosas.ui.requests.RequestFormat
import com.ucc.reserveosas.ui.requests.Tone

/** Screen 6: scan an activity's QR code at the venue and see whether it is authorized. */
@Composable
fun QrScannerScreen(vm: QrViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        ScreenHeader("Check a QR code", onBack)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                Button(
                    onClick = { vm.scan(context) },
                    enabled = !vm.checking,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(if (vm.result != null || vm.error != null) "Scan another QR code" else "Scan QR code", style = MaterialTheme.typography.titleMedium) }

                when {
                    vm.checking -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    vm.result != null -> ResultCard(vm.result!!)
                    vm.error != null -> StatusBanner("Not recognized", vm.error!!, Tone.Danger)
                    else -> Text(
                        "Point the camera at the QR code on the activity's approved request form or on the organizer's phone. " +
                            "You'll see right away whether the activity is authorized today.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text("No camera, or the code won't scan?", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp))
                OutlinedTextField(
                    value = vm.manualCode,
                    onValueChange = { vm.manualCode = it.trim() },
                    label = { Text("Code or QR link") },
                    singleLine = true,
                    enabled = !vm.checking,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); vm.checkManual() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { focus.clearFocus(); vm.checkManual() },
                    enabled = !vm.checking && vm.manualCode.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Check code") }
            }
        }
    }
}

@Composable
private fun ResultCard(r: QrResult) {
    val tone = when (r.status) {
        "Authorized" -> Tone.Success
        "Expired" -> Tone.Pending
        else -> Tone.Danger
    }
    StatusBanner(r.status, r.reason ?: if (r.status == "Authorized") "This activity is approved by OSAS." else null, tone)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(r.title ?: "", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Line("Reference", r.reference_code)
            Line("Organization", r.organization)
            Line("Date", RequestFormat.dateRange(r.activity_date, r.end_date))
            Line("Time", RequestFormat.timeRange(r.start_time, r.end_time))
            Line("Venue", r.venue)
            Line("Campus", r.campus_name)
            Line("QR valid until", RequestFormat.date(r.expiration_date))
        }
    }
}

/** The big coloured verdict at the top. */
@Composable
private fun StatusBanner(title: String, detail: String?, tone: Tone) {
    Surface(color = tone.background, contentColor = tone.text, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                when (tone) {
                    Tone.Success -> "✓"
                    Tone.Danger -> "✕"
                    else -> "!"
                },
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
}

@Composable
private fun Line(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
