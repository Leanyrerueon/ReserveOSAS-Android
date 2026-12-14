package com.ucc.reserveosas.qr

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.QrResult
import kotlinx.coroutines.launch

/**
 * Screen 6: scan an activity's QR code and check it (GET qr/verify). The camera screen is Google's
 * code scanner (Play services), so the app needs no camera permission. Works signed in or not.
 */
class QrViewModel : ViewModel() {
    var result by mutableStateOf<QrResult?>(null)
        private set
    /** A problem: unknown code, no connection, scanner unavailable. */
    var error by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var manualCode by mutableStateOf("")

    /** Opens Google's scanner; a scanned code is checked right away. */
    fun scan(context: Context) {
        error = null
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { barcode -> check(barcode.rawValue.orEmpty()) }
            .addOnFailureListener {
                error = "The scanner couldn't start on this phone (it needs Google Play services). " +
                    "Type the code from the QR link below instead."
            }
        // Cancelled (Back pressed in the scanner): nothing to do.
    }

    fun checkManual() = check(manualCode)

    /** Checks a scanned or typed value: the QR link (…/qr/verify?code=…) or the code itself. */
    fun check(raw: String) {
        val code = extractCode(raw)
        if (code == null) {
            result = null
            error = "This QR code is not recognized by ReserveOSAS."
            return
        }
        if (checking) return
        checking = true
        error = null
        result = null
        viewModelScope.launch {
            when (val r = apiCall { verifyQr(code) }) {
                is Outcome.Ok -> result = r.data
                is Outcome.Fail -> error = r.message
            }
            checking = false
        }
    }

    fun clear() {
        result = null
        error = null
        manualCode = ""
    }

    companion object {
        private val HEX = Regex("^[A-Fa-f0-9]{16,128}$")

        /** The `code` of a ReserveOSAS QR link, or a bare code; null for anything else. */
        fun extractCode(raw: String): String? {
            val text = raw.trim()
            if (text.isEmpty()) return null
            Regex("""[?&]code=([^&#\s]+)""").find(text)?.let { m ->
                return java.net.URLDecoder.decode(m.groupValues[1], "UTF-8").takeIf { HEX.matches(it) }
            }
            return text.takeIf { HEX.matches(it) }
        }
    }
}
