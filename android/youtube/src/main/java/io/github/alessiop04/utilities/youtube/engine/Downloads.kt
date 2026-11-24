package io.github.alessiop04.utilities.youtube.engine

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.os.StatFs
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import io.github.alessiop04.utilities.util.Format
import io.github.alessiop04.utilities.util.FriendlyException
import io.github.alessiop04.utilities.work.Jobs
import java.io.File
import java.io.IOException

/** Avvia i download come lavori in background (continuano anche chiudendo l'app). */
object Downloads {
    const val TOOL_ID = "youtube"

    fun start(context: Context, video: Video, choice: Choice): Int {
        val app = context.applicationContext
        return Jobs.start(app, TOOL_ID, video.title, tag = video.thumbnail) { progress -> run(app, video, choice, progress) }
    }

    private suspend fun run(context: Context, video: Video, choice: Choice, progress: Jobs.Progress): Jobs.Result {
        val tmpDir = File(context.noBackupFilesDir, "youtube-tmp").apply { mkdirs() }
        cleanLeftovers(tmpDir)
        // file temporanei + file finale, con un po' di margine
        val needed = choice.size.takeIf { it > 0 }?.let { it * 2 + 50_000_000 }
        if (needed != null && StatFs(tmpDir.path).availableBytes < needed) {
            throw FriendlyException("Spazio insufficiente: servono circa ${Format.bytes(needed)} liberi.")
        }
        val stamp = System.currentTimeMillis()
        val parts = choice.streams.mapIndexed { i, stream -> Fetcher.Part(stream, File(tmpDir, "${video.id}-$stamp-$i")) }
        val muxed = File(tmpDir, "${video.id}-$stamp.${choice.output.extension}")
        var uri: Uri? = null
        try {
            progress.update("Avvio…", 0f)
            var lastReport = 0L
            Fetcher.download(parts) { done, total ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastReport > 300) {
                    lastReport = now
                    progress.update("${Format.bytes(done)} di ${Format.bytes(total)}", 0.96f * done / total)
                }
            }
            progress.update("Ultimi ritocchi…", 0.96f)
            val muxStart = SystemClock.elapsedRealtime()
            combine(parts.map { it.file }, muxed, choice.output, video.durationSeconds) {
                progress.update("Ultimi ritocchi…", 0.96f + 0.03f * it)
            }
            parts.forEach { it.file.delete() } // libera spazio prima della copia
            val copyStart = SystemClock.elapsedRealtime()
            val name = Formats.fileName(video.title, (choice as? Choice.Video)?.label, choice.output)
            val target = MediaStoreFiles.create(context, name, choice.output).also { uri = it }
            context.contentResolver.openOutputStream(target, "w")!!.use { out ->
                muxed.inputStream().use { it.copyTo(out, 1 shl 20) }
            }
            MediaStoreFiles.publish(context, target)
            Log.i(
                "Downloads",
                "${choice.output} ${Format.bytes(muxed.length())}: unione ${copyStart - muxStart} ms, copia ${SystemClock.elapsedRealtime() - copyStart} ms",
            )
            val size = runCatching { context.contentResolver.openFileDescriptor(target, "r")?.use { it.statSize } }.getOrNull() ?: choice.size
            History.add(
                context,
                Saved(
                    id = stamp,
                    title = video.title,
                    author = video.author,
                    uri = target,
                    mime = choice.output.mime,
                    isVideo = choice.output.isVideo,
                    quality = if (choice is Choice.Video) "${choice.label} · ${choice.detail}" else choice.detail,
                    size = size,
                    thumbnail = History.saveThumbnail(context, stamp, video.thumbnail),
                ),
            )
            return Jobs.Result(target, choice.output.mime, if (choice.output.isVideo) "Video salvato in galleria" else "Audio salvato")
        } catch (e: Throwable) {
            uri?.let { MediaStoreFiles.delete(context, it) }
            throw e
        } finally {
            parts.forEach { it.file.delete() }
            muxed.delete()
        }
    }

    /**
     * Dai flussi separati di YouTube al file finale. WebM e Opus si riuniscono copiando i blocchi (pochi secondi
     * anche per un 4K); MP4 e M4A con il muxer di Android. Se un file WebM avesse una forma inattesa, si ripiega
     * sul muxer di Android: più lento ma generico.
     */
    private fun combine(inputs: List<File>, output: File, format: Output, durationSeconds: Long, onProgress: (Float) -> Unit) {
        try {
            when (format) {
                Output.WEBM -> WebmMerge.run(inputs[0], inputs[1], output, onProgress)
                Output.OPUS -> OggOpus.run(inputs[0], output, onProgress)
                Output.MP4, Output.M4A -> Mp4Merge.run(inputs, output, audioOnly = format == Output.M4A, onProgress)
            }
            // Verifica: Android deve leggere il file e trovarci tutte le tracce, altrimenti si rifà col muxer
            val check = MediaExtractor()
            try {
                check.setDataSource(output.path)
                if (check.trackCount != inputs.size) throw IOException("tracce: ${check.trackCount}")
                val sample = java.nio.ByteBuffer.allocate(4 shl 20)
                for (i in 0 until check.trackCount) check.selectTrack(i)
                if (check.readSampleData(sample, 0) <= 0) throw IOException("nessun campione leggibile")
            } finally {
                check.release()
            }
            return
        } catch (e: Exception) {
            Log.w("Downloads", "unione rapida non riuscita, uso il muxer di Android", e)
        }
        Remux.run(inputs, output, format.muxerFormat, durationSeconds * 1_000_000, onProgress)
    }

    /** File temporanei rimasti da download interrotti bruscamente (es. telefono spento). */
    private fun cleanLeftovers(dir: File) {
        val dayAgo = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.filter { it.lastModified() < dayAgo }?.forEach { it.delete() }
    }
}

/** Le ultime scelte dell'utente, riproposte la volta dopo. */
class YoutubePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("youtube", Context.MODE_PRIVATE)

    var audioMode: Boolean
        get() = prefs.getBoolean("audio", false)
        set(value) = prefs.edit { putBoolean("audio", value) }

    var height: Int
        get() = prefs.getInt("height", 1080)
        set(value) = prefs.edit { putInt("height", value) }

    var audioOutput: Output
        get() = runCatching { Output.valueOf(prefs.getString("audio_output", Output.M4A.name)!!) }.getOrDefault(Output.M4A)
        set(value) = prefs.edit { putString("audio_output", value.name) }

    fun defaultChoice(video: Video): Choice? {
        val audio = video.audioChoices.firstOrNull { it.output == audioOutput } ?: video.audioChoices.firstOrNull()
        val clip = Formats.defaultVideo(video.videoChoices, height)
        return if (audioMode) audio ?: clip else clip ?: audio
    }

    fun remember(choice: Choice, video: Video) {
        when (choice) {
            is Choice.Video -> {
                audioMode = false
                // Si memorizza la qualità solo se scelta davvero: se era la proposta (magari la massima di un
                // video vecchio, es. 240p), la preferenza resta quella di prima.
                if (choice != Formats.defaultVideo(video.videoChoices, height)) height = choice.height
            }
            is Choice.Audio -> {
                audioMode = true
                audioOutput = choice.output
            }
        }
    }
}
