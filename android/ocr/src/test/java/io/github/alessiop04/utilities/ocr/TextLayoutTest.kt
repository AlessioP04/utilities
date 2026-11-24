package io.github.alessiop04.utilities.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class TextLayoutTest {
    private fun block(vararg lines: String) = Block(lines.toList(), 0, 0, 0, 0)

    @Test
    fun linesKeepTheLayout() {
        val blocks = listOf(block("Via Roma 12", "00100 Roma"), block("Tel. 06 1234"))
        assertEquals("Via Roma 12\n00100 Roma\n\nTel. 06 1234", TextLayout.asLines(blocks))
    }

    @Test
    fun paragraphsJoinLinesAndHyphenatedWords() {
        val blocks = listOf(block("Nel mezzo del cammin di nostra vi-", "ta mi ritrovai per una selva", "oscura"))
        assertEquals("Nel mezzo del cammin di nostra vita mi ritrovai per una selva oscura", TextLayout.asParagraphs(blocks))
    }

    @Test
    fun paragraphsKeepRealDashes() {
        val blocks = listOf(block("Milano -", "Roma"), block("anti-", "Covid"))
        assertEquals("Milano - Roma\n\nanti- Covid", TextLayout.asParagraphs(blocks))
    }
}
