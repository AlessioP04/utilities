package io.github.alessiop04.utilities.youtube.engine

import io.github.alessiop04.utilities.util.FriendlyException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/**
 * Scarica i flussi di YouTube a blocchi da 8 MB, alcuni in parallelo: YouTube rallenta le richieste di
 * file interi, mentre i blocchi viaggiano alla velocità piena della connessione.
 */
object Fetcher {
    private const val CHUNK = 8L * 1024 * 1024
    private const val PARALLEL = 4
    private const val RETRIES = 4

    class Part(val stream: StreamRef, val file: File)

    /** Scarica tutti i [parts] (es. video e audio insieme); [onProgress] riceve byte scaricati e totali. */
    suspend fun download(parts: List<Part>, onProgress: (Long, Long) -> Unit) {
        val sizes = parts.map { if (it.stream.size > 0) it.stream.size else probeSize(it.stream.url) }
        val total = sizes.sum()
        val done = AtomicLong()
        val channels = parts.mapIndexed { i, part ->
            RandomAccessFile(part.file, "rw").apply { setLength(sizes[i]) }.channel
        }
        try {
            val queue = ArrayDeque<Triple<Int, Long, Long>>() // parte, inizio, fine (inclusa)
            parts.indices.forEach { i ->
                var start = 0L
                while (start < sizes[i]) {
                    val end = minOf(start + CHUNK, sizes[i]) - 1
                    queue += Triple(i, start, end)
                    start = end + 1
                }
            }
            val lock = Mutex()
            // coroutineScope aspetta che tutti i blocchi siano scaricati prima di chiudere i file
            coroutineScope {
                repeat(PARALLEL) {
                    launch {
                        while (true) {
                            val (i, start, end) = lock.withLock { queue.removeFirstOrNull() } ?: break
                            fetchChunk(parts[i].stream.url, start, end, channels[i]) { n ->
                                onProgress(done.addAndGet(n), total)
                            }
                        }
                    }
                }
            }
        } finally {
            channels.forEach(FileChannel::close)
        }
    }

    private suspend fun fetchChunk(url: String, start: Long, end: Long, channel: FileChannel, onBytes: (Long) -> Unit) {
        var position = start
        var attempt = 0
        while (position <= end) {
            coroutineContext.ensureActive()
            val conn = open(url, position, end)
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_FORBIDDEN || code == 410) {
                    throw FriendlyException("YouTube ha rifiutato il download (il link scade dopo qualche ora): riprova.")
                }
                if (code != HttpURLConnection.HTTP_PARTIAL) throw IOException("HTTP $code")
                conn.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (position <= end) {
                        coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        val wrap = ByteBuffer.wrap(buffer, 0, n)
                        while (wrap.hasRemaining()) position += channel.write(wrap, position)
                        onBytes(n.toLong())
                    }
                }
                if (position <= end) throw IOException("blocco incompleto")
            } catch (e: IOException) {
                if (++attempt > RETRIES) throw e
                kotlinx.coroutines.delay(1_000L * attempt)
            } finally {
                conn.disconnect()
            }
        }
    }

    /** Dimensione di un flusso quando YouTube non la indica: si chiede il primo byte e si legge il totale. */
    private fun probeSize(url: String): Long {
        val conn = open(url, 0, 0)
        try {
            val range = conn.getHeaderField("Content-Range") ?: throw IOException("dimensione sconosciuta")
            return range.substringAfterLast('/').toLong()
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String, start: Long, end: Long) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", Extractor.USER_AGENT)
        setRequestProperty("Range", "bytes=$start-$end")
    }
}
