package io.github.alessiop04.utilities.youtube.engine

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * Lettura e scrittura essenziali del formato EBML/WebM, quanto basta per i file DASH di YouTube.
 * Serve a riunire audio e video copiando i blocchi così come sono: con l'estrattore di Android ogni
 * pacchetto attraversa un processo di sistema, e un video 1440p richiedeva oltre un minuto.
 */
internal object Ebml {
    const val EBML_HEADER = 0x1A45DFA3L
    const val SEGMENT = 0x18538067L
    const val INFO = 0x1549A966L
    const val TRACKS = 0x1654AE6BL
    const val TRACK_ENTRY = 0xAEL
    const val TRACK_NUMBER = 0xD7L
    const val TRACK_UID = 0x73C5L
    const val CODEC_ID = 0x86L
    const val CODEC_PRIVATE = 0x63A2L
    const val CUES = 0x1C53BB6BL
    const val CUE_POINT = 0xBBL
    const val CUE_TIME = 0xB3L
    const val CUE_TRACK_POSITIONS = 0xB7L
    const val CUE_TRACK = 0xF7L
    const val CUE_CLUSTER_POSITION = 0xF1L
    const val CLUSTER = 0x1F43B675L
    const val TIMECODE = 0xE7L
    const val SIMPLE_BLOCK = 0xA3L
    const val BLOCK_GROUP = 0xA0L
    const val BLOCK = 0xA1L
    const val DISCARD_PADDING = 0x75A2L

    /** Un elemento: dove inizia l'intestazione, dove iniziano i dati, quanti byte di dati. */
    class Element(val id: Long, val start: Long, val dataStart: Long, val size: Long) {
        val end get() = dataStart + size
        val totalSize get() = end - start
    }

    /** Legge l'intestazione di un elemento da un array a partire da [pos]. */
    fun element(data: ByteArray, pos: Int): Element {
        var p = pos
        val idLen = length(data[p].toInt() and 0xFF)
        var id = 0L
        repeat(idLen) { id = (id shl 8) or (data[p++].toLong() and 0xFF) }
        val sizeLen = length(data[p].toInt() and 0xFF)
        var size = (data[p++].toLong() and 0xFF) and (0xFFL shr sizeLen)
        repeat(sizeLen - 1) { size = (size shl 8) or (data[p++].toLong() and 0xFF) }
        if (size == (1L shl (7 * sizeLen)) - 1) throw IOException("dimensione sconosciuta non supportata")
        return Element(id, pos.toLong(), p.toLong(), size)
    }

    /** Legge l'intestazione di un elemento dal file alla posizione [pos]. */
    fun element(file: RandomAccessFile, pos: Long): Element {
        val head = ByteArray(16)
        file.seek(pos)
        val n = file.read(head)
        if (n < 2) throw IOException("file troncato")
        val e = element(head, 0)
        return Element(e.id, pos, pos + e.dataStart, e.size)
    }

    fun children(data: ByteArray, parent: Element): List<Element> {
        val list = ArrayList<Element>()
        var p = parent.dataStart.toInt()
        while (p < parent.end) {
            val e = element(data, p)
            list += e
            p = e.end.toInt()
        }
        return list
    }

    fun uint(data: ByteArray, e: Element): Long {
        var v = 0L
        for (i in e.dataStart.toInt() until e.end.toInt()) v = (v shl 8) or (data[i].toLong() and 0xFF)
        return v
    }

    fun sint(data: ByteArray, e: Element): Long {
        val bits = (e.size * 8).toInt()
        val v = uint(data, e)
        return if (bits in 1..63 && v and (1L shl (bits - 1)) != 0L) v - (1L shl bits) else v
    }

    fun read(file: RandomAccessFile, e: Element): ByteArray {
        val bytes = ByteArray(e.totalSize.toInt())
        file.seek(e.start)
        file.readFully(bytes)
        return bytes
    }

    private fun length(first: Int): Int {
        for (i in 0 until 8) if (first and (0x80 shr i) != 0) return i + 1
        throw IOException("intestazione EBML non valida")
    }

    // --- scrittura ---

    fun id(out: ByteArrayOutputStream, id: Long) {
        val len = when {
            id > 0xFFFFFF -> 4
            id > 0xFFFF -> 3
            id > 0xFF -> 2
            else -> 1
        }
        for (i in len - 1 downTo 0) out.write((id shr (8 * i)).toInt() and 0xFF)
    }

    /** Dimensione sempre su 8 byte: così la lunghezza degli elementi si conosce prima di scriverli. */
    fun size8(out: ByteArrayOutputStream, size: Long) {
        out.write(0x01)
        for (i in 6 downTo 0) out.write((size shr (8 * i)).toInt() and 0xFF)
    }

    fun master(id: Long, content: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        id(this, id)
        size8(this, content.size.toLong())
        write(content)
    }.toByteArray()

    /** Intero senza segno su 8 byte (dimensione fissa, vedi [size8]). */
    fun uint8(id: Long, value: Long): ByteArray = ByteArrayOutputStream().apply {
        id(this, id)
        write(0x88) // dimensione: 8 byte
        for (i in 7 downTo 0) write((value shr (8 * i)).toInt() and 0xFF)
    }.toByteArray()

    fun uint1(id: Long, value: Int): ByteArray = ByteArrayOutputStream().apply {
        id(this, id)
        write(0x81)
        write(value)
    }.toByteArray()
}

/** Un file WebM di YouTube già "letto": intestazioni, traccia e posizione dei cluster. */
internal class WebmFile(val path: File) {
    val file = RandomAccessFile(path, "r")
    val header: ByteArray
    val info: ByteArray
    val track: ByteArray
    val trackEntry: Ebml.Element
    val trackNumber: Int
    val codecId: String
    val codecPrivate: ByteArray?
    val clusters = ArrayList<Pair<Ebml.Element, Long>>() // cluster e il suo tempo

    init {
        val ebml = Ebml.element(file, 0)
        if (ebml.id != Ebml.EBML_HEADER) throw IOException("non è un file WebM")
        header = Ebml.read(file, ebml)
        val segment = Ebml.element(file, ebml.end)
        if (segment.id != Ebml.SEGMENT) throw IOException("segmento mancante")
        val segmentEnd = minOf(segment.end, file.length())
        var info: ByteArray? = null
        var tracks: ByteArray? = null
        var pos = segment.dataStart
        while (pos < segmentEnd) {
            val e = Ebml.element(file, pos)
            when (e.id) {
                Ebml.INFO -> info = Ebml.read(file, e)
                Ebml.TRACKS -> tracks = Ebml.read(file, e)
                Ebml.CLUSTER -> {
                    val head = ByteArray(32).also { file.seek(e.dataStart); file.read(it) }
                    val first = Ebml.element(head, 0)
                    if (first.id != Ebml.TIMECODE) throw IOException("cluster senza tempo")
                    clusters += e to Ebml.uint(head, first)
                }
            }
            pos = e.end
        }
        this.info = info ?: throw IOException("informazioni mancanti")
        val trackBytes = tracks ?: throw IOException("tracce mancanti")
        val entries = Ebml.children(trackBytes, Ebml.element(trackBytes, 0)).filter { it.id == Ebml.TRACK_ENTRY }
        trackEntry = entries.singleOrNull() ?: throw IOException("attesa una sola traccia")
        track = trackBytes.copyOfRange(trackEntry.start.toInt(), trackEntry.end.toInt())
        val fields = Ebml.children(track, Ebml.element(track, 0))
        trackNumber = fields.first { it.id == Ebml.TRACK_NUMBER }.let { Ebml.uint(track, it).toInt() }
        codecId = fields.firstOrNull { it.id == Ebml.CODEC_ID }?.let { String(track, it.dataStart.toInt(), it.size.toInt()) }.orEmpty()
        codecPrivate = fields.firstOrNull { it.id == Ebml.CODEC_PRIVATE }?.let { track.copyOfRange(it.dataStart.toInt(), it.end.toInt()) }
    }

    /** La voce della traccia con numero e identificativo nuovi. */
    fun trackEntryAs(number: Int): ByteArray {
        val out = ByteArrayOutputStream()
        for (f in Ebml.children(track, Ebml.element(track, 0))) {
            when (f.id) {
                Ebml.TRACK_NUMBER -> out.write(Ebml.uint1(Ebml.TRACK_NUMBER, number))
                Ebml.TRACK_UID -> out.write(Ebml.uint8(Ebml.TRACK_UID, number.toLong()))
                else -> out.write(track, f.start.toInt(), f.totalSize.toInt())
            }
        }
        return Ebml.master(Ebml.TRACK_ENTRY, out.toByteArray())
    }

    /** Visita i blocchi di un cluster (dati già in memoria): [onBlock] riceve l'offset del numero di traccia. */
    fun forEachBlock(data: ByteArray, onBlock: (Ebml.Element, Ebml.Element?) -> Unit) {
        for (child in Ebml.children(data, Ebml.element(data, 0))) {
            when (child.id) {
                Ebml.SIMPLE_BLOCK -> onBlock(child, null)
                Ebml.BLOCK_GROUP -> {
                    val inner = Ebml.children(data, child)
                    inner.firstOrNull { it.id == Ebml.BLOCK }?.let { onBlock(it, inner.firstOrNull { e -> e.id == Ebml.DISCARD_PADDING }) }
                }
            }
        }
    }

    fun close() = file.close()
}

/** Riunisce il video VP9 e l'audio Opus di YouTube in un unico WebM, con indice per lo spostamento rapido. */
internal object WebmMerge {
    fun run(videoPath: File, audioPath: File, output: File, onProgress: (Float) -> Unit) {
        val video = WebmFile(videoPath)
        val audio = WebmFile(audioPath)
        try {
            if (video.trackNumber > 126 || audio.trackNumber > 126) throw IOException("numero di traccia inatteso")
            val tracks = Ebml.master(Ebml.TRACKS, video.trackEntryAs(1) + audio.trackEntryAs(2))
            // Cluster dei due file in ordine di tempo (a parità prima il video)
            val order = (video.clusters.map { Triple(video, it.first, it.second) } + audio.clusters.map { Triple(audio, it.first, it.second) })
                .sortedWith(compareBy({ it.third }, { if (it.first === video) 0 else 1 }))
            // Indice (Cues) di dimensione fissa: un punto per ogni cluster video, che inizia sempre con un fotogramma chiave
            val cuesSize = 12 + 27L * video.clusters.size
            val before = video.info.size + tracks.size + cuesSize
            val positions = HashMap<Ebml.Element, Long>()
            var offset = before
            for ((_, cluster, _) in order) {
                positions[cluster] = offset
                offset += cluster.totalSize
            }
            val cues = ByteArrayOutputStream().apply {
                for ((cluster, time) in video.clusters) {
                    val positionsEntry = Ebml.uint1(Ebml.CUE_TRACK, 1) + Ebml.uint8(Ebml.CUE_CLUSTER_POSITION, positions.getValue(cluster))
                    write(smallMaster(Ebml.CUE_POINT, Ebml.uint8(Ebml.CUE_TIME, time) + smallMaster(Ebml.CUE_TRACK_POSITIONS, positionsEntry)))
                }
            }.toByteArray().let { Ebml.master(Ebml.CUES, it) }
            check(cues.size.toLong() == cuesSize) { "indice di dimensione inattesa" }

            FileChannel.open(output.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING).use { out ->
                fun write(bytes: ByteArray) {
                    val buffer = ByteBuffer.wrap(bytes)
                    while (buffer.hasRemaining()) out.write(buffer)
                }
                write(video.header)
                write(ByteArrayOutputStream().apply { Ebml.id(this, Ebml.SEGMENT); Ebml.size8(this, offset) }.toByteArray())
                write(video.info)
                write(tracks)
                write(cues)
                var done = 0L
                for ((source, cluster, _) in order) {
                    val target = if (source === video) 1 else 2
                    if (source.trackNumber == target) {
                        // stesso numero di traccia: copia diretta dal file, velocissima
                        var copied = 0L
                        while (copied < cluster.totalSize) {
                            copied += source.file.channel.transferTo(cluster.start + copied, cluster.totalSize - copied, out)
                        }
                    } else {
                        val data = Ebml.read(source.file, cluster)
                        source.forEachBlock(data) { block, _ ->
                            val p = block.dataStart.toInt()
                            if (data[p].toInt() and 0xFF != (0x80 or source.trackNumber)) throw IOException("blocco di un'altra traccia")
                            data[p] = (0x80 or target).toByte()
                        }
                        write(data)
                    }
                    done += cluster.totalSize
                    onProgress(done.toFloat() / offset)
                }
            }
        } finally {
            video.close()
            audio.close()
        }
    }

    /** Elemento con contenuto piccolo (< 127 byte): dimensione su un solo byte. */
    private fun smallMaster(id: Long, content: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        Ebml.id(this, id)
        write(0x80 or content.size)
        write(content)
    }.toByteArray()
}
