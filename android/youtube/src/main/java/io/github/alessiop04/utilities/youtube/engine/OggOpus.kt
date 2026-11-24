package io.github.alessiop04.utilities.youtube.engine

import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.random.Random

/**
 * Trasforma l'audio Opus di YouTube (contenitore WebM) in un file .opus standard (contenitore Ogg), il formato
 * che leggono i lettori musicali. I pacchetti audio si copiano identici: nessuna perdita di qualità.
 */
internal object OggOpus {
    fun run(input: File, output: File, onProgress: (Float) -> Unit) {
        val webm = WebmFile(input)
        try {
            if (webm.codecId != "A_OPUS") throw IOException("audio non Opus: ${webm.codecId}")
            val head = webm.codecPrivate?.takeIf { it.size >= 19 && String(it, 0, 8) == "OpusHead" }
                ?: throw IOException("intestazione Opus mancante")
            BufferedOutputStream(output.outputStream(), 1 shl 16).use { out ->
                val writer = PageWriter(out)
                writer.page(listOf(head), granule = 0, flags = 0x02) // inizio flusso
                writer.page(listOf(opusTags()), granule = 0, flags = 0)
                var granule = 0L
                val pending = ArrayList<ByteArray>()
                var pendingSegments = 0
                var pendingGranule = 0L
                var lastData: ByteArray? = null
                var trimmed = 0L
                webm.clusters.forEachIndexed { index, (cluster, _) ->
                    val data = Ebml.read(webm.file, cluster)
                    webm.forEachBlock(data) { block, discard ->
                        val p = block.dataStart.toInt()
                        val flags = data[p + 3].toInt()
                        if (flags and 0x06 != 0) throw IOException("lacing non supportato")
                        val packet = data.copyOfRange(p + 4, block.end.toInt())
                        // Il blocco precedente sicuramente non è l'ultimo: si può mettere in pagina.
                        // Pagine da circa un secondo (50 pacchetti da 20 ms) e mai oltre i 255 segmenti di Ogg.
                        lastData?.let {
                            val segments = it.size / 255 + 1
                            if (pending.size >= 50 || pendingSegments + segments > 255) {
                                writer.page(pending, pendingGranule, flags = 0)
                                pending.clear()
                                pendingSegments = 0
                            }
                            granule += samples(it)
                            pending += it
                            pendingSegments += segments
                            pendingGranule = granule
                        }
                        lastData = packet
                        if (discard != null) trimmed = Ebml.sint(data, discard) * 48_000 / 1_000_000_000
                    }
                    onProgress((index + 1f) / webm.clusters.size)
                }
                val last = lastData ?: throw IOException("nessun pacchetto audio")
                if (pendingSegments + last.size / 255 + 1 > 255) {
                    writer.page(pending, pendingGranule, flags = 0)
                    pending.clear()
                }
                granule += samples(last)
                pending += last
                // L'ultima pagina dichiara meno campioni se l'encoder ha aggiunto silenzio in coda (DiscardPadding)
                writer.page(pending, granule - trimmed, flags = 0x04) // fine flusso
            }
        } finally {
            webm.close()
        }
    }

    /** Campioni (a 48 kHz) contenuti in un pacchetto Opus, dal suo primo byte (RFC 6716, sezione 3.1). */
    fun samples(packet: ByteArray): Long {
        val toc = packet[0].toInt() and 0xFF
        val config = toc shr 3
        val frame48k = when {
            config < 12 -> intArrayOf(480, 960, 1920, 2880)[config and 3] // SILK: 10, 20, 40, 60 ms
            config < 16 -> intArrayOf(480, 960)[config and 1] // ibrido: 10, 20 ms
            else -> intArrayOf(120, 240, 480, 960)[config and 3] // CELT: 2,5, 5, 10, 20 ms
        }
        val frames = when (toc and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (packet.size > 1) packet[1].toInt() and 0x3F else 1
        }
        return frame48k.toLong() * frames
    }

    private fun opusTags(): ByteArray = ByteArrayOutputStream().apply {
        val vendor = "Utilities".toByteArray()
        write("OpusTags".toByteArray())
        writeIntLe(vendor.size)
        write(vendor)
        writeIntLe(0) // nessun commento
    }.toByteArray()

    private fun ByteArrayOutputStream.writeIntLe(v: Int) {
        for (i in 0 until 4) write((v shr (8 * i)) and 0xFF)
    }

    /** Scrittura delle pagine Ogg (RFC 3533). */
    private class PageWriter(private val out: OutputStream) {
        private val serial = Random.nextInt()
        private var sequence = 0

        fun page(packets: List<ByteArray>, granule: Long, flags: Int) {
            val lacing = ByteArrayOutputStream()
            for (p in packets) {
                var left = p.size
                while (left >= 255) {
                    lacing.write(255)
                    left -= 255
                }
                lacing.write(left)
            }
            val segments = lacing.toByteArray()
            if (segments.size > 255) throw IOException("pagina Ogg troppo grande")
            val header = ByteArray(27 + segments.size)
            "OggS".toByteArray().copyInto(header)
            header[4] = 0 // versione
            header[5] = flags.toByte()
            for (i in 0 until 8) header[6 + i] = (granule shr (8 * i)).toByte()
            for (i in 0 until 4) header[14 + i] = (serial shr (8 * i)).toByte()
            for (i in 0 until 4) header[18 + i] = (sequence shr (8 * i)).toByte()
            header[26] = segments.size.toByte()
            segments.copyInto(header, 27)
            var crc = crc(0, header)
            for (p in packets) crc = crc(crc, p)
            for (i in 0 until 4) header[22 + i] = (crc shr (8 * i)).toByte()
            out.write(header)
            for (p in packets) out.write(p)
            sequence++
        }

        private fun crc(start: Int, data: ByteArray): Int {
            var crc = start
            for (b in data) crc = (crc shl 8) xor TABLE[((crc ushr 24) xor (b.toInt() and 0xFF)) and 0xFF]
            return crc
        }

        companion object {
            /** CRC-32 di Ogg: polinomio 0x04C11DB7, senza riflessione. */
            private val TABLE = IntArray(256) { i ->
                var r = i shl 24
                repeat(8) { r = if (r and 0x80000000.toInt() != 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
                r
            }
        }
    }
}
