package io.github.alessiop04.utilities.youtube.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.nio.ByteBuffer

/**
 * Riunisce audio e video (o "ripulisce" un audio) in un file normale senza ricodificare: copia i pacchetti
 * così come sono, quindi non perde qualità. Usa solo componenti di Android (niente FFmpeg).
 */
object Remux {
    /**
     * [output] va nella memoria privata dell'app: il muxer scrive a piccoli pezzi, e sulla memoria condivisa
     * (galleria) ogni scrittura passa da un livello di sistema lento. Il file finito si copia poi in un colpo.
     * [durationUs]: durata nota del video, per la percentuale (i file di YouTube a volte non la riportano).
     */
    fun run(inputs: List<File>, output: File, format: Int, durationUs: Long, onProgress: (Float) -> Unit) {
        val muxer = MediaMuxer(output.path, format)
        val tracks = inputs.map { file ->
            val extractor = MediaExtractor().apply { setDataSource(file.path) }
            val index = (0 until extractor.trackCount).firstOrNull {
                val mime = extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty()
                mime.startsWith("video/") || mime.startsWith("audio/")
            } ?: error("nessuna traccia in ${file.name}")
            extractor.selectTrack(index)
            val trackFormat = extractor.getTrackFormat(index)
            Track(extractor, muxer.addTrack(trackFormat), trackFormat)
        }
        val duration = maxOf(durationUs, tracks.maxOf { it.durationUs }, 1)
        val start = SystemClock.elapsedRealtime()
        var samples = 0
        try {
            muxer.start()
            // Grande abbastanza per i fotogrammi chiave dei video 4K; se non basta si ingrandisce.
            var buffer = ByteBuffer.allocateDirect(maxOf(4 shl 20, tracks.maxOf { it.maxInputSize }))
            val info = MediaCodec.BufferInfo()
            var lastReport = 0L
            while (true) {
                // Interleaving: si scrive sempre il pacchetto che viene prima nel tempo. Tempo e fine traccia
                // sono tenuti in memoria: chiederli ogni volta al sistema rallentava parecchio.
                var track: Track? = null
                for (t in tracks) if (!t.done && (track == null || t.time < track.time)) track = t
                if (track == null) break
                val extractor = track.extractor
                buffer.clear()
                val size = try {
                    extractor.readSampleData(buffer, 0)
                } catch (_: IllegalArgumentException) {
                    buffer = ByteBuffer.allocateDirect(extractor.sampleSize.toInt() + (1 shl 20))
                    continue
                }
                if (size < 0) {
                    track.done = true
                    continue
                }
                val flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                info.set(0, size, track.time, flags)
                muxer.writeSampleData(track.muxerIndex, buffer, info)
                samples++
                if (track.time - lastReport > 2_000_000) {
                    lastReport = track.time
                    onProgress((track.time.toFloat() / duration).coerceIn(0f, 1f))
                }
                track.next()
            }
            muxer.stop()
            Log.i("Remux", "$samples pacchetti in ${SystemClock.elapsedRealtime() - start} ms")
        } finally {
            tracks.forEach { it.extractor.release() }
            muxer.release()
        }
    }

    private class Track(val extractor: MediaExtractor, val muxerIndex: Int, format: MediaFormat) {
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
        val maxInputSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
        var time = extractor.sampleTime
        var done = time < 0

        fun next() {
            done = !extractor.advance()
            if (!done) {
                time = extractor.sampleTime
                done = time < 0
            }
        }
    }
}
