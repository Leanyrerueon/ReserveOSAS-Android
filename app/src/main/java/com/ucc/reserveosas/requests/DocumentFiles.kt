package com.ucc.reserveosas.requests

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.model.RequestDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Downloads a request's PDF (GET documents/download, with the sign-in token) into the app's cache,
 * and opens it in the phone's PDF viewer through a FileProvider (res/xml/file_paths.xml).
 */
object DocumentFiles {
    /** Answers: the saved file, or a message to show. */
    sealed interface Result {
        data class Saved(val file: File) : Result
        data class Failed(val message: String) : Result
    }

    suspend fun download(context: Context, doc: RequestDocument): Result =
        // Built from the app's own API address, not the server's `download_url`: that one comes from
        // APP_URL in the hosting .env and breaks whenever APP_URL is out of date.
        fetch(context, Api.BASE_URL + "documents/download?id=" + doc.id, "document_${doc.id}.pdf")

    /** The printable request form (GET requests/print), to print and wet-sign. */
    suspend fun downloadRequestForm(context: Context, requestId: Int): Result =
        fetch(context, Api.BASE_URL + "requests/print?id=" + requestId, "request_form_$requestId.pdf")

    private suspend fun fetch(context: Context, url: String, fileName: String): Result = withContext(Dispatchers.IO) {
        try {
            val res = Api.service.download(url)
            val body = res.body()
            when {
                res.code() == 401 -> {
                    if (Api.token != null) Api.onSessionEnded?.invoke("Please sign in again.")
                    Result.Failed("Please sign in again.")
                }
                res.code() == 403 -> Result.Failed("You are not allowed to open this document.")
                res.code() == 404 -> Result.Failed("This document's file was not found on the server. Ask OSAS to check it.")
                !res.isSuccessful || body == null -> Result.Failed("Could not download the document (error ${res.code()}). Please try again.")
                body.contentType()?.type == "text" ->   // An HTML error page instead of the file.
                    Result.Failed("The server did not send a PDF. Please try again later.")
                else -> {
                    val dir = File(context.cacheDir, "documents").apply { mkdirs() }
                    val file = File(dir, fileName)
                    body.byteStream().use { input -> file.outputStream().use { input.copyTo(it) } }
                    Result.Saved(file)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.Failed("Could not reach the server. Check your internet connection and try again.")
        }
    }

    /** Opens the PDF in another app. Returns a message when the phone has no PDF viewer. */
    fun open(context: Context, file: File): String? {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/pdf")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            null
        } catch (e: ActivityNotFoundException) {
            "No app on this phone can open PDF files. Install a PDF viewer (for example Google Drive) and try again."
        }
    }

    /** Removes downloaded PDFs (on sign-out, so the next user can't find them). */
    fun clear(context: Context) {
        File(context.cacheDir, "documents").deleteRecursively()
    }
}
