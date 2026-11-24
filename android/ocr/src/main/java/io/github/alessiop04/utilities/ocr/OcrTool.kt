package io.github.alessiop04.utilities.ocr

import androidx.compose.runtime.Composable
import io.github.alessiop04.utilities.tools.SharedInput
import io.github.alessiop04.utilities.tools.Tool

/** Strumento "Testo da foto". */
class OcrTool : Tool {
    @Composable
    override fun Screen(input: SharedInput?, onBack: () -> Unit) = OcrScreen((input as? SharedInput.Image)?.uri, onBack)
}
