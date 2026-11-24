package io.github.alessiop04.utilities.youtube.engine

import android.util.LruCache
import io.github.alessiop04.utilities.util.FriendlyException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.YoutubeMusicPremiumContentException
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Un video di YouTube con le scelte di download possibili. */
data class Video(
    val id: String,
    val url: String,
    val title: String,
    val author: String,
    val durationSeconds: Long,
    val thumbnail: String?,
    val videoChoices: List<Choice.Video>,
    val audioChoices: List<Choice.Audio>,
)

/** Legge i dati di un video con NewPipeExtractor (lo stesso motore dell'app NewPipe). */
object Extractor {
    const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    @Volatile
    private var initialized = false

    private fun init() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                NewPipe.init(HttpDownloader)
                initialized = true
            }
        }
    }

    /** Errore se il link non è di un video (canale, playlist, altro sito). */
    fun checkLink(url: String) {
        init()
        when (ServiceList.YouTube.getLinkTypeByUrl(url)) {
            StreamingService.LinkType.STREAM -> Unit
            StreamingService.LinkType.PLAYLIST -> throw FriendlyException("È il link di una playlist: per ora si scarica un video alla volta.")
            StreamingService.LinkType.CHANNEL -> throw FriendlyException("È il link di un canale: apri un singolo video e condividi quello.")
            else -> throw FriendlyException("Questo non sembra il link di un video di YouTube.")
        }
    }

    /** Video letti da poco: riaprire lo stesso link è istantaneo (i link di download valgono qualche ora). */
    private val cache = LruCache<String, Pair<Long, Video>>(12)
    private const val CACHE_MS = 60 * 60 * 1000L

    suspend fun load(url: String): Video {
        cache[url]?.let { (time, video) -> if (System.currentTimeMillis() - time < CACHE_MS) return video }
        return fetch(url).also { cache.put(url, System.currentTimeMillis() to it) }
    }

    private suspend fun fetch(url: String): Video = withContext(Dispatchers.IO) {
        checkLink(url)
        val info = try {
            StreamInfo.getInfo(ServiceList.YouTube, url)
        } catch (e: Exception) {
            throw FriendlyException(describe(e), e)
        }
        if (info.streamType == StreamType.LIVE_STREAM || info.streamType == StreamType.AUDIO_LIVE_STREAM) {
            throw FriendlyException("Le dirette non si possono scaricare (potrai farlo quando saranno finite).")
        }
        val videos = info.videoOnlyStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
            .map { StreamRef(it.content, it.itag, it.itagItem?.contentLength ?: -1, it.codec.orEmpty(), height = it.height, fps = it.fps) }
        // Alcuni video hanno anche tracce doppiate in altre lingue: si tiene l'audio originale
        val audioStreams = info.audioStreams.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
        val original = audioStreams.filter { it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL }.ifEmpty { audioStreams }
        val audios = original.map { StreamRef(it.content, it.itag, it.itagItem?.contentLength ?: -1, it.codec.orEmpty(), bitrate = it.averageBitrate) }
        val videoChoices = Formats.video(videos, audios)
        val audioChoices = Formats.audio(audios)
        if (videoChoices.isEmpty() && audioChoices.isEmpty()) {
            throw FriendlyException("YouTube non offre formati scaricabili per questo video.")
        }
        Video(
            id = info.id,
            url = info.url,
            title = info.name,
            author = info.uploaderName.orEmpty(),
            durationSeconds = info.duration,
            // la miniatura più nitida fino a 1280 px (le più grandi sono inutili e lente)
            thumbnail = info.thumbnails.filter { it.width in 1..1280 }.maxByOrNull { it.width }?.url ?: info.thumbnails.firstOrNull()?.url,
            videoChoices = videoChoices,
            audioChoices = audioChoices,
        )
    }

    private fun describe(e: Exception): String = when (e) {
        is AgeRestrictedContentException -> "Video vietato ai minori: YouTube lo mostra solo con l'accesso, quindi non si può scaricare."
        is GeographicRestrictionException -> "Questo video non è disponibile in Italia."
        is PaidContentException -> "È un contenuto a pagamento."
        is PrivateContentException -> "Il video è privato."
        is YoutubeMusicPremiumContentException -> "Brano riservato agli abbonati a YouTube Music Premium."
        is ContentNotAvailableException -> "Video non disponibile (rimosso o bloccato)."
        is ReCaptchaException -> "YouTube chiede una verifica anti-robot: riprova tra un po'."
        is ExtractionException -> "YouTube ha cambiato qualcosa e il video non si legge. Controlla se c'è un aggiornamento dell'app."
        is IOException -> io.github.alessiop04.utilities.util.Http.describe(e)
        else -> "Errore inatteso (${e.javaClass.simpleName})."
    }

    /** Il "client HTTP" che NewPipeExtractor usa per parlare con YouTube. */
    private object HttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val conn = URL(request.url()).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = request.httpMethod()
                conn.connectTimeout = 15_000
                conn.readTimeout = 20_000
                conn.instanceFollowRedirects = true
                var hasAgent = false
                for ((name, values) in request.headers()) {
                    if (name.equals("User-Agent", ignoreCase = true)) hasAgent = true
                    values.forEachIndexed { i, value -> if (i == 0) conn.setRequestProperty(name, value) else conn.addRequestProperty(name, value) }
                }
                if (!hasAgent) conn.setRequestProperty("User-Agent", USER_AGENT)
                request.dataToSend()?.let { data ->
                    conn.doOutput = true
                    conn.outputStream.use { it.write(data) }
                }
                val code = conn.responseCode
                if (code == 429) throw ReCaptchaException("reCaptcha Challenge requested", request.url())
                val body = (if (code >= 400) conn.errorStream else conn.inputStream)?.use { it.readBytes().toString(Charsets.UTF_8) }
                val headers = conn.headerFields.filterKeys { it != null }
                return Response(code, conn.responseMessage.orEmpty(), headers, body, conn.url.toString())
            } finally {
                conn.disconnect()
            }
        }
    }
}
