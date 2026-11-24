package io.github.alessiop04.utilities.youtube.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatsTest {
    private fun v(itag: Int, height: Int, fps: Int, codec: String, size: Long = 1000) = StreamRef("u$itag", itag, size, codec, height = height, fps = fps)
    private fun a(itag: Int, codec: String, kbps: Int, size: Long = 100) = StreamRef("a$itag", itag, size, codec, bitrate = kbps)

    // Formati reali di un video 4K a 60 fps (Big Buck Bunny), come li restituisce YouTube
    private val videos = listOf(
        v(315, 2160, 60, "vp9"), v(401, 2160, 60, "av01.0.13M.08"),
        v(308, 1440, 60, "vp9"), v(400, 1440, 60, "av01.0.12M.08"),
        v(299, 1080, 60, "avc1.64002A"), v(303, 1080, 60, "vp9"),
        v(298, 720, 60, "avc1.4D4020"), v(302, 720, 60, "vp9"),
        v(135, 480, 30, "avc1.4D401F"), v(244, 480, 30, "vp9"),
        v(160, 144, 30, "avc1.4D400C"),
    )
    private val audios = listOf(a(139, "mp4a.40.5", 48), a(140, "mp4a.40.2", 128), a(249, "opus", 50), a(251, "opus", 160))

    @Test
    fun videoChoices_preferMp4AndFallBackToWebmAbove1080p() {
        val choices = Formats.video(videos, audios)
        assertEquals(listOf("2160p60", "1440p60", "1080p60", "720p60", "480p", "144p"), choices.map { it.label })
        assertEquals(listOf(Output.WEBM, Output.WEBM, Output.MP4, Output.MP4, Output.MP4, Output.MP4), choices.map { it.output })
        assertEquals(251, choices[0].audio.itag) // VP9 con Opus 160 kbps
        assertEquals(140, choices[2].audio.itag) // H.264 con AAC 128 kbps
        assertEquals(1100L, choices[2].size)
    }

    @Test
    fun webmWinsWhenItIsSmoother() {
        val choices = Formats.video(listOf(v(136, 720, 30, "avc1.4D401F"), v(302, 720, 60, "vp9")), audios)
        assertEquals(Output.WEBM, choices.single().output)
        assertEquals("720p60", choices.single().label)
    }

    @Test
    fun unknownSizeIsReportedAsUnknown() {
        val choices = Formats.video(listOf(v(137, 1080, 30, "avc1.640028", size = -1)), audios)
        assertEquals(-1L, choices.single().size)
    }

    @Test
    fun audioChoices() {
        val choices = Formats.audio(audios)
        assertEquals(listOf(251, 140), choices.map { it.audio.itag })
        assertEquals("Opus · 160 kbps", choices[0].detail)
    }

    @Test
    fun defaultVideoIsBestNotAbovePreference() {
        val choices = Formats.video(videos, audios)
        assertEquals("1080p60", Formats.defaultVideo(choices, 1080)?.label)
        assertEquals("480p", Formats.defaultVideo(choices, 600)?.label)
        assertEquals("144p", Formats.defaultVideo(choices, 100)?.label)
        assertNull(Formats.defaultVideo(emptyList(), 1080))
    }

    @Test
    fun fileNamesAreSafe() {
        assertEquals("AC DC - Back in Black (1080p).mp4", Formats.fileName("AC/DC - Back in Black", "1080p", Output.MP4))
        assertEquals("Che cos'è (720p).webm", Formats.fileName("Che cos'è?", "720p", Output.WEBM))
        assertEquals("video.m4a", Formats.fileName("  ...  ", null, Output.M4A))
        assertEquals(120 + ".opus".length, Formats.fileName("x".repeat(300), null, Output.OPUS).length)
    }
}
