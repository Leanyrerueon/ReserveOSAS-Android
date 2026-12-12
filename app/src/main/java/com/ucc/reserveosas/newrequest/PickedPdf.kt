package com.ucc.reserveosas.newrequest

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A PDF the user chose for one document slot, copied into the app's cache so it survives rotation. */
data class PickedPdf(val name: String, val sizeBytes: Long, val file: File)

object PdfPicker {
    sealed interface Result {
        data class Ok(val pdf: PickedPdf) : Result
        data class Failed(val message: String) : Result
    }

    /**
     * Copies the chosen file for [key] into cache/uploads/, checking it the way the website does:
     * a real PDF (starts with "%PDF-") and no bigger than [maxMb].
     */
    suspend fun copy(context: Context, uri: Uri, key: String, label: String, maxMb: Int): Result = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var name = "document.pdf"
            var size = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { name = it }
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
            val maxBytes = maxMb.toLong() * 1024 * 1024
            if (size > maxBytes) return@withContext Result.Failed("$label: the file is larger than $maxMb MB.")

            val dir = File(context.cacheDir, "uploads").apply { mkdirs() }
            val target = File(dir, "$key.pdf")
            val copied = resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { input.copyTo(it) }
            } ?: return@withContext Result.Failed("$label: the file could not be read.")

            val head = ByteArray(5)
            val read = target.inputStream().use { it.read(head) }
            when {
                read < 5 || String(head, Charsets.US_ASCII) != "%PDF-" -> {
                    target.delete()
                    Result.Failed("$label: only scanned PDF files are accepted.")
                }
                copied > maxBytes -> {
                    target.delete()
                    Result.Failed("$label: the file is larger than $maxMb MB.")
                }
                // The server checks the name too: it must end in .pdf (scanner apps sometimes leave it out).
                else -> Result.Ok(PickedPdf(if (name.endsWith(".pdf", ignoreCase = true)) name else "$name.pdf", copied, target))
            }
        } catch (e: Exception) {
            Result.Failed("$label: the file could not be read.")
        }
    }

    /** Removes chosen copies (after submitting, saving a draft, or signing out). */
    fun clear(context: Context) {
        File(context.cacheDir, "uploads").deleteRecursively()
    }
}
