package io.github.alessiop04.utilities.tools

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.alessiop04.utilities.ui.AppIcons

/** Contenuto arrivato da un'altra app (menu "Condividi"). */
sealed interface SharedInput {
    data class Link(val url: String) : SharedInput
    data class Image(val uri: Uri) : SharedInput
}

/** Ciò che ogni strumento (un modulo Gradle a sé) offre all'app. */
interface Tool {
    /** Schermata dello strumento. [input] è il contenuto condiviso da un'altra app, se c'è. */
    @Composable
    fun Screen(input: SharedInput?, onBack: () -> Unit)

    /** Se true, i contenuti condivisi si gestiscono in un pannello sopra l'app di partenza ([QuickSheet]). */
    val hasQuickSheet: Boolean get() = false

    @Composable
    fun QuickSheet(input: SharedInput, onDone: () -> Unit) = Unit
}

data class ToolInfo(
    /** Identificativo dello strumento (es. nelle preferenze e nelle notifiche). */
    val id: String,
    val title: String,
    val tagline: String,
    val description: String,
    val icon: ImageVector,
    val colors: List<Color>,
    val accepts: (SharedInput) -> Boolean,
)

/** Tutti gli strumenti esistenti. Per aggiungerne uno: nuovo modulo + una voce qui + una in Tools (app). */
object Catalog {
    val tools: List<ToolInfo> = listOf(
        ToolInfo(
            id = "youtube",
            title = "Scarica video",
            tagline = "Video e musica da YouTube",
            description = "Incolla un link o condividilo dall'app YouTube: scegli la qualità e il file finisce in galleria o tra la musica.",
            icon = AppIcons.Download,
            colors = listOf(Color(0xFFFF9F43), Color(0xFFF5455C)),
            accepts = { it is SharedInput.Link && Links.isYoutube(it.url) },
        ),
        ToolInfo(
            id = "ocr",
            title = "Testo da foto",
            tagline = "Copia il testo da un'immagine",
            description = "Fotografa un documento, un cartello o uno screenshot: il testo viene riconosciuto sul telefono, pronto da copiare.",
            icon = AppIcons.TextScan,
            colors = listOf(Color(0xFF2DD4BF), Color(0xFF3B82F6)),
            accepts = { it is SharedInput.Image },
        ),
    )

    fun byId(id: String?): ToolInfo? = tools.firstOrNull { it.id == id }

    fun forInput(input: SharedInput): ToolInfo? = tools.firstOrNull { it.accepts(input) }
}

object Links {
    private val url = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val youtubeHosts = Regex("""^https?://((www|m|music)\.)?(youtube\.com|youtu\.be|youtube-nocookie\.com)/""", RegexOption.IGNORE_CASE)

    /** Il primo link in un testo condiviso (alcune app aggiungono titolo o descrizione attorno al link). */
    fun firstUrl(text: String): String? = url.find(text)?.value?.trimEnd('.', ',', ')', ']', ';', '!', '?')

    fun isYoutube(url: String): Boolean = youtubeHosts.containsMatchIn(url.trim())
}
