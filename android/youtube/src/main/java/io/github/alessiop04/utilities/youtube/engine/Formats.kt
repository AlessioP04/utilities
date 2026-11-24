package io.github.alessiop04.utilities.youtube.engine

import android.media.MediaMuxer

/** Un flusso scaricabile di YouTube (solo video o solo audio), già indipendente da NewPipe. */
data class StreamRef(
    val url: String,
    val itag: Int,
    /** Byte, o -1 se YouTube non lo dice. */
    val size: Long,
    val codec: String,
    val height: Int = 0,
    val fps: Int = 0,
    /** kbit/s (audio). */
    val bitrate: Int = 0,
)

/** Formato del file salvato. */
enum class Output(val extension: String, val mime: String, val muxerFormat: Int, val isVideo: Boolean) {
    MP4("mp4", "video/mp4", MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, true),
    WEBM("webm", "video/webm", MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM, true),
    M4A("m4a", "audio/mp4", MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, false),
    OPUS("opus", "audio/ogg", MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG, false),
}

sealed interface Choice {
    val key: String
    val label: String
    val detail: String
    val size: Long
    val output: Output
    val streams: List<StreamRef>

    data class Video(val height: Int, val fps: Int, val video: StreamRef, val audio: StreamRef, override val output: Output) : Choice {
        override val key get() = "v${video.itag}"
        override val label get() = "${height}p" + if (fps > 30) fps.toString() else ""
        override val detail get() = if (output == Output.MP4) "MP4" else "WebM"
        override val size get() = if (video.size > 0 && audio.size > 0) video.size + audio.size else -1
        override val streams get() = listOf(video, audio)
    }

    data class Audio(val audio: StreamRef, override val output: Output) : Choice {
        override val key get() = "a${audio.itag}"
        override val label get() = if (output == Output.OPUS) "Qualità migliore" else "Massima compatibilità"
        override val detail get() = (if (output == Output.OPUS) "Opus" else "M4A") + " · ${audio.bitrate} kbps"
        override val size get() = audio.size
        override val streams get() = listOf(audio)
    }
}

/**
 * Quali scelte proporre. YouTube fornisce video e audio separati: li riuniamo con il muxer di Android, che
 * gestisce H.264 + AAC in MP4 (compatibile ovunque) e VP9 + Opus in WebM (per le risoluzioni oltre il 1080p).
 * Si scartano AV1 e HDR: pesanti da riprodurre su molti telefoni.
 */
object Formats {
    private fun isH264(s: StreamRef) = s.codec.startsWith("avc1")
    private fun isVp9(s: StreamRef) = s.codec == "vp9" || s.codec.startsWith("vp09.00")
    private fun isAac(s: StreamRef) = s.codec.startsWith("mp4a.40")
    private fun isOpus(s: StreamRef) = s.codec == "opus"

    fun video(videos: List<StreamRef>, audios: List<StreamRef>): List<Choice.Video> {
        val aac = audios.filter(::isAac).maxByOrNull { it.bitrate }
        val opus = audios.filter(::isOpus).maxByOrNull { it.bitrate }
        return videos.filter { it.height > 0 }.groupBy { it.height }.toSortedMap(reverseOrder()).mapNotNull { (height, list) ->
            val h264 = list.filter(::isH264).maxByOrNull { it.fps }
            val vp9 = list.filter(::isVp9).maxByOrNull { it.fps }
            when {
                // H.264 se ha almeno la stessa fluidità del VP9 (a parità, MP4 è più compatibile)
                h264 != null && aac != null && (vp9 == null || opus == null || h264.fps >= vp9.fps) ->
                    Choice.Video(height, h264.fps, h264, aac, Output.MP4)
                vp9 != null && opus != null -> Choice.Video(height, vp9.fps, vp9, opus, Output.WEBM)
                h264 != null && aac != null -> Choice.Video(height, h264.fps, h264, aac, Output.MP4)
                else -> null
            }
        }
    }

    fun audio(audios: List<StreamRef>): List<Choice.Audio> = listOfNotNull(
        audios.filter(::isOpus).maxByOrNull { it.bitrate }?.let { Choice.Audio(it, Output.OPUS) },
        audios.filter(::isAac).maxByOrNull { it.bitrate }?.let { Choice.Audio(it, Output.M4A) },
    )

    /** La qualità più alta non oltre [preferredHeight], altrimenti la più bassa disponibile. */
    fun defaultVideo(choices: List<Choice.Video>, preferredHeight: Int): Choice.Video? =
        choices.firstOrNull { it.height <= preferredHeight } ?: choices.lastOrNull()

    /** Nome file sicuro per ogni file system, dal titolo del video. */
    fun fileName(title: String, suffix: String?, output: Output): String {
        val clean = title
            .replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim().trim('.')
            .take(120)
            .ifEmpty { "video" }
        return (if (suffix != null) "$clean ($suffix)" else clean) + "." + output.extension
    }
}
