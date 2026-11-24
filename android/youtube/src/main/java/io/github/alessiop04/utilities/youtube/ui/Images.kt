package io.github.alessiop04.utilities.youtube.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Piccolo caricatore di immagini (miniature): evita una libreria intera per poche immagini. */
private object ImageCache {
    val memory = LruCache<String, ImageBitmap>(40)

    fun load(key: String, maxWidth: Int): ImageBitmap? = try {
        val bytes = if (key.startsWith("http")) {
            val conn = URL(key).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            try {
                conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        } else {
            File(key).readBytes()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

/** Immagine da internet o da un file locale, con dissolvenza all'arrivo. */
@Composable
fun Thumbnail(source: String?, modifier: Modifier = Modifier, maxWidth: Int = 720) {
    var image by remember(source) { mutableStateOf(source?.let { ImageCache.memory[it] }) }
    LaunchedEffect(source) {
        if (image == null && source != null) {
            image = withContext(Dispatchers.IO) { ImageCache.load(source, maxWidth) }?.also { ImageCache.memory.put(source, it) }
        }
    }
    val alpha by animateFloatAsState(if (image != null) 1f else 0f, tween(250), label = "fade")
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        image?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(alpha))
        }
    }
}

fun File.asSource(): String = path
