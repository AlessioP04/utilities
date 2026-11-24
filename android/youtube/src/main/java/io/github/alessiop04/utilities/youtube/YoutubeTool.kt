package io.github.alessiop04.utilities.youtube

import androidx.compose.runtime.Composable
import io.github.alessiop04.utilities.tools.SharedInput
import io.github.alessiop04.utilities.tools.Tool
import io.github.alessiop04.utilities.youtube.ui.QuickSheet
import io.github.alessiop04.utilities.youtube.ui.YoutubeScreen

/** Strumento "Scarica video": punto d'ingresso caricato dalla base (vedi Catalog). */
class YoutubeTool : Tool {
    @Composable
    override fun Screen(input: SharedInput?, onBack: () -> Unit) = YoutubeScreen((input as? SharedInput.Link)?.url, onBack)

    override val hasQuickSheet get() = true

    @Composable
    override fun QuickSheet(input: SharedInput, onDone: () -> Unit) {
        if (input is SharedInput.Link) QuickSheet(input.url, onDone)
    }
}
