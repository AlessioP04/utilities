package io.github.alessiop04.utilities.youtube.engine

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * Da MP4 "frammentati" (quelli DASH di YouTube, un file per traccia) a un MP4/M4A normale, copiando i dati
 * così come sono e ricostruendo solo gli indici. Con l'estrattore di Android ogni pacchetto attraversa un
 * processo di sistema: un video 1080p richiedeva un quarto d'ora di secondi, così bastano pochi istanti.
 */
internal object Mp4Merge {
    /** Un blocco di campioni contigui nel file d'origine (un "trun"). */
    private class Chunk(val track: Track, val offset: Long, val length: Long, val firstSample: Int, val count: Int, val startTime: Long) {
        var newOffset = 0L
    }

    private class Track(val file: RandomAccessFile) {
        var trackId = 0
        var timescale = 0L
        var movieTimescale = 1000L
        var language = ByteArray(2) { 0x55.toByte() } // "und"
        var isVideo = false
        var width = 0
        var height = 0
        var hdlr = ByteArray(0)
        var mediaHeader = ByteArray(0) // vmhd o smhd
        var dinf = ByteArray(0)
        var stsd = ByteArray(0)
        var editList: List<Pair<Long, Long>> = emptyList() // durata (tempi del filmato d'origine), inizio (tempi della traccia)
        var defaultDuration = 0L
        var defaultSize = 0L
        var defaultFlags = 0
        val durations = LongArrayList()
        val sizes = LongArrayList()
        val compositionOffsets = LongArrayList()
        val sync = ArrayList<Int>() // indici (da 1) dei fotogrammi chiave
        val chunks = ArrayList<Chunk>()
        var mediaDuration = 0L
    }

    fun run(inputs: List<File>, output: File, audioOnly: Boolean, onProgress: (Float) -> Unit) {
        val tracks = inputs.map { parse(RandomAccessFile(it, "r")) }
        try {
            // Video prima, poi audio: ordine abituale delle tracce
            val ordered = tracks.sortedBy { if (it.isVideo) 0 else 1 }
            val allChunks = ordered.flatMap { it.chunks }.sortedBy { it.startTime.toDouble() / it.track.timescale }
            val payload = allChunks.sumOf { it.length }
            FileChannel.open(output.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING).use { out ->
                fun write(bytes: ByteArray) {
                    val buffer = ByteBuffer.wrap(bytes)
                    while (buffer.hasRemaining()) out.write(buffer)
                }
                write(ftyp(audioOnly))
                // intestazione "mdat" a 64 bit: i video lunghi superano i 4 GB
                write(ByteArrayOutputStream().apply {
                    DataOutputStream(this).apply {
                        writeInt(1)
                        writeBytes("mdat")
                        writeLong(16 + payload)
                    }
                }.toByteArray())
                var position = out.position()
                var done = 0L
                for (chunk in allChunks) {
                    chunk.newOffset = position
                    var copied = 0L
                    val source = chunk.track.file.channel
                    while (copied < chunk.length) copied += source.transferTo(chunk.offset + copied, chunk.length - copied, out)
                    position += chunk.length
                    done += chunk.length
                    onProgress(done.toFloat() / payload)
                }
                write(moov(ordered))
            }
        } finally {
            tracks.forEach { it.file.close() }
        }
    }

    // --- lettura del file frammentato ---

    private fun parse(file: RandomAccessFile): Track {
        val track = Track(file)
        var pos = 0L
        val length = file.length()
        while (pos + 8 <= length) {
            file.seek(pos)
            var size = file.readInt().toLong() and 0xFFFFFFFFL
            val type = ByteArray(4).also { file.readFully(it) }.decodeToString()
            var header = 8
            if (size == 1L) {
                size = file.readLong()
                header = 16
            } else if (size == 0L) {
                size = length - pos
            }
            if (size < header) throw IOException("box non valido")
            when (type) {
                "moov" -> {
                    val data = ByteArray((size - header).toInt()).also { file.readFully(it) }
                    parseMoov(track, data)
                }
                "moof" -> {
                    val data = ByteArray((size - header).toInt()).also { file.readFully(it) }
                    parseMoof(track, data, pos)
                }
            }
            pos += size
        }
        if (track.timescale == 0L || track.stsd.isEmpty() || track.hdlr.isEmpty()) throw IOException("MP4 incompleto")
        if (track.sizes.size == 0) throw IOException("nessun campione")
        return track
    }

    /** Figli di un box (dati senza intestazione): tipo, inizio dei dati, fine. */
    private fun children(data: ByteArray, from: Int = 0, to: Int = data.size): List<Triple<String, Int, Int>> {
        val list = ArrayList<Triple<String, Int, Int>>()
        var p = from
        while (p + 8 <= to) {
            var size = u32(data, p)
            val type = String(data, p + 4, 4, Charsets.ISO_8859_1)
            var header = 8
            if (size == 1L) {
                size = u64(data, p + 8)
                header = 16
            } else if (size == 0L) {
                size = (to - p).toLong()
            }
            list += Triple(type, p + header, (p + size).toInt())
            p += size.toInt()
        }
        return list
    }

    private fun boxBytes(data: ByteArray, child: Triple<String, Int, Int>): ByteArray {
        // ricostruisce il box completo con intestazione standard a 32 bit
        val content = data.copyOfRange(child.second, child.third)
        return box(child.first) { write(content) }
    }

    private fun parseMoov(track: Track, moov: ByteArray) {
        for (c in children(moov)) when (c.first) {
            "mvhd" -> track.movieTimescale = if (moov[c.second].toInt() == 1) u32(moov, c.second + 20) else u32(moov, c.second + 12)
            "trak" -> for (t in children(moov, c.second, c.third)) when (t.first) {
                "tkhd" -> {
                    val v1 = moov[t.second].toInt() == 1
                    track.trackId = u32(moov, t.second + if (v1) 20 else 12).toInt()
                    track.width = (u32(moov, t.third - 8) shr 16).toInt()
                    track.height = (u32(moov, t.third - 4) shr 16).toInt()
                }
                "edts" -> children(moov, t.second, t.third).firstOrNull { it.first == "elst" }?.let { e ->
                    val v1 = moov[e.second].toInt() == 1
                    val count = u32(moov, e.second + 4).toInt()
                    var p = e.second + 8
                    track.editList = List(count) {
                        val entry = if (v1) u64(moov, p) to s64(moov, p + 8) else u32(moov, p) to s32(moov, p + 4)
                        p += if (v1) 20 else 12
                        entry
                    }
                }
                "mdia" -> for (m in children(moov, t.second, t.third)) when (m.first) {
                    "mdhd" -> {
                        val v1 = moov[m.second].toInt() == 1
                        track.timescale = u32(moov, m.second + if (v1) 20 else 12)
                        val lang = m.second + if (v1) 32 else 20
                        track.language = moov.copyOfRange(lang, lang + 2)
                    }
                    "hdlr" -> {
                        track.hdlr = boxBytes(moov, m)
                        track.isVideo = String(moov, m.second + 8, 4, Charsets.ISO_8859_1) == "vide"
                    }
                    "minf" -> for (i in children(moov, m.second, m.third)) when (i.first) {
                        "vmhd", "smhd" -> track.mediaHeader = boxBytes(moov, i)
                        "dinf" -> track.dinf = boxBytes(moov, i)
                        "stbl" -> children(moov, i.second, i.third).firstOrNull { it.first == "stsd" }?.let { track.stsd = boxBytes(moov, it) }
                    }
                }
            }
            "mvex" -> children(moov, c.second, c.third).firstOrNull { it.first == "trex" }?.let { x ->
                track.defaultDuration = u32(moov, x.second + 12)
                track.defaultSize = u32(moov, x.second + 16)
                track.defaultFlags = u32(moov, x.second + 20).toInt()
            }
        }
    }

    private fun parseMoof(track: Track, moof: ByteArray, moofStart: Long) {
        for (traf in children(moof).filter { it.first == "traf" }) {
            val boxes = children(moof, traf.second, traf.third)
            val tfhd = boxes.first { it.first == "tfhd" }
            val tfhdFlags = u32(moof, tfhd.second).toInt() and 0xFFFFFF
            var p = tfhd.second + 8 // dopo versione/flag e track_ID
            var base = moofStart
            if (tfhdFlags and 0x01 != 0) { base = u64(moof, p); p += 8 }
            if (tfhdFlags and 0x02 != 0) p += 4
            var defDuration = track.defaultDuration
            var defSize = track.defaultSize
            var defFlags = track.defaultFlags
            if (tfhdFlags and 0x08 != 0) { defDuration = u32(moof, p); p += 4 }
            if (tfhdFlags and 0x10 != 0) { defSize = u32(moof, p); p += 4 }
            if (tfhdFlags and 0x20 != 0) { defFlags = u32(moof, p).toInt(); p += 4 }
            var time = boxes.firstOrNull { it.first == "tfdt" }?.let { if (moof[it.second].toInt() == 1) u64(moof, it.second + 4) else u32(moof, it.second + 4) }
                ?: track.mediaDuration
            for (trun in boxes.filter { it.first == "trun" }) {
                val version = moof[trun.second].toInt()
                val flags = u32(moof, trun.second).toInt() and 0xFFFFFF
                val count = u32(moof, trun.second + 4).toInt()
                var q = trun.second + 8
                var dataOffset = 0L
                if (flags and 0x01 != 0) { dataOffset = s32(moof, q); q += 4 }
                var firstFlags: Int? = null
                if (flags and 0x04 != 0) { firstFlags = u32(moof, q).toInt(); q += 4 }
                val first = track.sizes.size
                var bytes = 0L
                val start = time
                for (i in 0 until count) {
                    val duration = if (flags and 0x100 != 0) u32(moof, q).also { q += 4 } else defDuration
                    val size = if (flags and 0x200 != 0) u32(moof, q).also { q += 4 } else defSize
                    val sampleFlags = if (flags and 0x400 != 0) u32(moof, q).toInt().also { q += 4 } else if (i == 0 && firstFlags != null) firstFlags else defFlags
                    val cto = if (flags and 0x800 != 0) (if (version == 0) u32(moof, q) else s32(moof, q)).also { q += 4 } else 0L
                    track.durations.add(duration)
                    track.sizes.add(size)
                    track.compositionOffsets.add(cto)
                    if (sampleFlags and 0x10000 == 0) track.sync += track.sizes.size // non "non-sync": fotogramma chiave
                    bytes += size
                    time += duration
                }
                if (count > 0) track.chunks += Chunk(track, base + dataOffset, bytes, first, count, start)
            }
            track.mediaDuration = time
        }
    }

    // --- scrittura del file normale ---

    private fun ftyp(audioOnly: Boolean) = box("ftyp") {
        writeBytes(if (audioOnly) "M4A " else "isom")
        writeInt(512)
        for (brand in if (audioOnly) listOf("M4A ", "isom", "mp42") else listOf("isom", "iso2", "avc1", "mp41")) writeBytes(brand)
    }

    private const val MOVIE_TIMESCALE = 1000L

    private fun moov(tracks: List<Track>): ByteArray {
        val movieDuration = tracks.maxOf { it.mediaDuration * MOVIE_TIMESCALE / it.timescale }
        return box("moov") {
            write(fullBox("mvhd", 1, 0) {
                writeLong(0); writeLong(0) // creazione, modifica
                writeInt(MOVIE_TIMESCALE.toInt())
                writeLong(movieDuration)
                writeInt(0x00010000) // velocità 1.0
                writeShort(0x0100) // volume 1.0
                writeShort(0); writeInt(0); writeInt(0)
                matrix()
                repeat(6) { writeInt(0) }
                writeInt(tracks.size + 1)
            })
            tracks.forEachIndexed { index, t -> write(trak(t, index + 1)) }
        }
    }

    private fun trak(t: Track, id: Int) = box("trak") {
        val duration = t.mediaDuration * MOVIE_TIMESCALE / t.timescale
        write(fullBox("tkhd", 1, 0x3) {
            writeLong(0); writeLong(0)
            writeInt(id)
            writeInt(0)
            writeLong(duration)
            writeInt(0); writeInt(0)
            writeShort(0) // livello
            writeShort(0) // gruppo alternativo
            writeShort(if (t.isVideo) 0 else 0x0100)
            writeShort(0)
            matrix()
            writeInt(t.width shl 16)
            writeInt(t.height shl 16)
        })
        if (t.editList.isNotEmpty()) {
            write(box("edts") {
                write(fullBox("elst", 1, 0) {
                    writeInt(t.editList.size)
                    for ((segment, mediaTime) in t.editList) {
                        // Nei file frammentati la durata 0 significa "fino alla fine": qui va scritta per esteso
                        val length = if (segment == 0L) (t.mediaDuration - maxOf(mediaTime, 0)) * MOVIE_TIMESCALE / t.timescale
                        else segment * MOVIE_TIMESCALE / t.movieTimescale
                        writeLong(length)
                        writeLong(mediaTime)
                        writeInt(0x00010000)
                    }
                })
            })
        }
        write(box("mdia") {
            write(fullBox("mdhd", 1, 0) {
                writeLong(0); writeLong(0)
                writeInt(t.timescale.toInt())
                writeLong(t.mediaDuration)
                write(t.language)
                writeShort(0)
            })
            write(t.hdlr)
            write(box("minf") {
                write(t.mediaHeader)
                write(t.dinf)
                write(stbl(t))
            })
        })
    }

    private fun stbl(t: Track) = box("stbl") {
        write(t.stsd)
        write(fullBox("stts", 0, 0) { runLength(t.durations) })
        if ((0 until t.compositionOffsets.size).any { t.compositionOffsets[it] != 0L }) {
            val negative = (0 until t.compositionOffsets.size).any { t.compositionOffsets[it] < 0 }
            write(fullBox("ctts", if (negative) 1 else 0, 0) { runLength(t.compositionOffsets) })
        }
        if (t.isVideo && t.sync.size < t.sizes.size) {
            write(fullBox("stss", 0, 0) {
                writeInt(t.sync.size)
                t.sync.forEach { writeInt(it) }
            })
        }
        write(fullBox("stsc", 0, 0) {
            val entries = ArrayList<Pair<Int, Int>>()
            t.chunks.forEachIndexed { i, c -> if (entries.isEmpty() || entries.last().second != c.count) entries += (i + 1) to c.count }
            writeInt(entries.size)
            for ((chunk, samples) in entries) { writeInt(chunk); writeInt(samples); writeInt(1) }
        })
        write(fullBox("stsz", 0, 0) {
            writeInt(0)
            writeInt(t.sizes.size)
            for (i in 0 until t.sizes.size) writeInt(t.sizes[i].toInt())
        })
        write(fullBox("co64", 0, 0) {
            writeInt(t.chunks.size)
            t.chunks.forEach { writeLong(it.newOffset) }
        })
    }

    private fun DataOutputStream.runLength(values: LongArrayList) {
        val runs = ArrayList<Pair<Int, Long>>()
        for (i in 0 until values.size) {
            val v = values[i]
            if (runs.isNotEmpty() && runs.last().second == v) runs[runs.lastIndex] = runs.last().first + 1 to v else runs += 1 to v
        }
        writeInt(runs.size)
        for ((count, value) in runs) { writeInt(count); writeInt(value.toInt()) }
    }

    private fun DataOutputStream.matrix() {
        for (v in intArrayOf(0x00010000, 0, 0, 0, 0x00010000, 0, 0, 0, 0x40000000)) writeInt(v)
    }

    private fun box(type: String, content: DataOutputStream.() -> Unit): ByteArray {
        val body = ByteArrayOutputStream().also { DataOutputStream(it).content() }.toByteArray()
        return ByteArrayOutputStream().apply {
            DataOutputStream(this).apply {
                writeInt(body.size + 8)
                writeBytes(type)
                write(body)
            }
        }.toByteArray()
    }

    private fun fullBox(type: String, version: Int, flags: Int, content: DataOutputStream.() -> Unit) = box(type) {
        writeInt((version shl 24) or flags)
        content()
    }

    private fun u32(d: ByteArray, p: Int): Long =
        ((d[p].toLong() and 0xFF) shl 24) or ((d[p + 1].toLong() and 0xFF) shl 16) or ((d[p + 2].toLong() and 0xFF) shl 8) or (d[p + 3].toLong() and 0xFF)

    private fun s32(d: ByteArray, p: Int): Long = u32(d, p).toInt().toLong()
    private fun u64(d: ByteArray, p: Int): Long = (u32(d, p) shl 32) or u32(d, p + 4)
    private fun s64(d: ByteArray, p: Int): Long = u64(d, p)
}

/** Lista di Long senza "boxing": per i video lunghi i campioni sono centinaia di migliaia. */
internal class LongArrayList {
    private var data = LongArray(1024)
    var size = 0
        private set

    fun add(v: Long) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }

    operator fun get(i: Int) = data[i]
}
