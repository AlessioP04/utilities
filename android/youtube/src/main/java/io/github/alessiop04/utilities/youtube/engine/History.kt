package io.github.alessiop04.utilities.youtube.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.core.graphics.scale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Un file scaricato. */
data class Saved(
    val id: Long,
    val title: String,
    val author: String,
    val uri: Uri,
    val mime: String,
    val isVideo: Boolean,
    val quality: String,
    val size: Long,
    /** Miniatura salvata in locale (si vede anche senza rete). */
    val thumbnail: File?,
)

/** Elenco dei download completati, salvato in un piccolo file JSON. */
object History {
    private const val MAX = 200
    private val _items = MutableStateFlow<List<Saved>?>(null)
    val items: StateFlow<List<Saved>?> = _items

    private fun dir(context: Context) = File(context.filesDir, "youtube").apply { mkdirs() }
    private fun file(context: Context) = File(dir(context), "history.json")
    fun thumbnailFile(context: Context, id: Long) = File(File(dir(context), "thumbs").apply { mkdirs() }, "$id.jpg")

    @Synchronized
    fun load(context: Context) {
        if (_items.value != null) return
        _items.value = try {
            val array = JSONArray(file(context).takeIf { it.exists() }?.readText() ?: "[]")
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Saved(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    author = o.optString("author"),
                    uri = Uri.parse(o.getString("uri")),
                    mime = o.getString("mime"),
                    isVideo = o.getBoolean("video"),
                    quality = o.optString("quality"),
                    size = o.optLong("size", -1),
                    thumbnail = thumbnailFile(context, o.getLong("id")).takeIf { it.exists() },
                )
            }
        } catch (e: Exception) {
            Log.w("History", "cronologia illeggibile", e)
            emptyList()
        }
    }

    fun add(context: Context, item: Saved) {
        load(context)
        _items.update { listOf(item) + it.orEmpty().take(MAX - 1) }
        save(context)
    }

    fun remove(context: Context, item: Saved) {
        _items.update { it.orEmpty().filterNot { s -> s.id == item.id } }
        item.thumbnail?.delete()
        save(context)
    }

    @Synchronized
    private fun save(context: Context) {
        val array = JSONArray()
        _items.value.orEmpty().forEach {
            array.put(
                JSONObject()
                    .put("id", it.id).put("title", it.title).put("author", it.author).put("uri", it.uri.toString())
                    .put("mime", it.mime).put("video", it.isVideo).put("quality", it.quality).put("size", it.size),
            )
        }
        val target = file(context)
        val tmp = File(target.path + ".tmp")
        tmp.writeText(array.toString())
        tmp.renameTo(target)
    }

    /** Scarica la miniatura e ne salva una copia piccola (360 px). */
    fun saveThumbnail(context: Context, id: Long, url: String?): File? {
        if (url == null) return null
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            val bytes = try {
                conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val width = 360
            val scaled = bitmap.scale(width, (bitmap.height * width / bitmap.width).coerceAtLeast(1))
            val out = thumbnailFile(context, id)
            out.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            out
        } catch (e: Exception) {
            Log.w("History", "miniatura non salvata", e)
            null
        }
    }
}
