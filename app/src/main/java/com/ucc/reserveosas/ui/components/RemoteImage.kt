package com.ucc.reserveosas.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

private sealed interface ImageState {
    data object Loading : ImageState
    data object Failed : ImageState
    data class Ready(val bitmap: ImageBitmap) : ImageState
}

/** Shows an image from the server (for example a QR code) without an image library. */
@Composable
fun RemoteImage(url: String, contentDescription: String, size: Dp, modifier: Modifier = Modifier) {
    val state by produceState<ImageState>(ImageState.Loading, url) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                Api.http.newCall(Request.Builder().url(url).header("Accept", "image/*").build()).execute().use { res ->
                    val bitmap = if (res.isSuccessful) res.body?.byteStream()?.use { BitmapFactory.decodeStream(it) } else null
                    bitmap?.let { ImageState.Ready(it.asImageBitmap()) }
                }
            }.getOrNull() ?: ImageState.Failed
        }
    }
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        when (val s = state) {
            ImageState.Loading -> CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            ImageState.Failed -> Text("Image unavailable", style = MaterialTheme.typography.bodySmall)
            is ImageState.Ready -> Image(s.bitmap, contentDescription, Modifier.size(size))
        }
    }
}
