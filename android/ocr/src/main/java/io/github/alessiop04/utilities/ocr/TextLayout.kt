package io.github.alessiop04.utilities.ocr

/** Un blocco di testo riconosciuto (un paragrafo, un'etichetta...) con le sue righe e la posizione nella foto. */
data class Block(val lines: List<String>, val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Come comporre il testo dei blocchi per copiarlo. */
object TextLayout {
    /** Righe come nella foto; blocchi separati da una riga vuota. */
    fun asLines(blocks: List<Block>): String = blocks.joinToString("\n\n") { it.lines.joinToString("\n") }

    /**
     * Ogni blocco diventa un paragrafo continuo: comodo per i testi di libri e documenti, dove le righe vanno a
     * capo solo per la larghezza della pagina. Le parole spezzate col trattino a fine riga si riuniscono.
     */
    fun asParagraphs(blocks: List<Block>): String = blocks.joinToString("\n\n") { block ->
        buildString {
            for (line in block.lines.map { it.trim() }.filter { it.isNotEmpty() }) {
                when {
                    isEmpty() -> append(line)
                    endsWith("-") && length > 1 && this[length - 2].isLetter() && line.first().isLowerCase() -> {
                        setLength(length - 1)
                        append(line)
                    }
                    else -> append(' ').append(line)
                }
            }
        }
    }
}
