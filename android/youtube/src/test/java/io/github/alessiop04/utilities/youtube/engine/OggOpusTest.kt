package io.github.alessiop04.utilities.youtube.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class OggOpusTest {
    private fun packet(toc: Int, vararg rest: Int) = byteArrayOf(toc.toByte(), *rest.map { it.toByte() }.toByteArray())

    @Test
    fun samplesFromToc() {
        assertEquals(960L, OggOpus.samples(packet((31 shl 3) or 0))) // CELT 20 ms, 1 frame (tipico di YouTube)
        assertEquals(1920L, OggOpus.samples(packet((15 shl 3) or 1))) // ibrido 20 ms, 2 frame
        assertEquals(2880L, OggOpus.samples(packet((3 shl 3) or 0))) // SILK 60 ms
        assertEquals(3 * 960L, OggOpus.samples(packet((31 shl 3) or 3, 3))) // codice 3: numero di frame nel 2° byte
        assertEquals(120L, OggOpus.samples(packet((16 shl 3) or 0))) // CELT 2,5 ms
    }
}
