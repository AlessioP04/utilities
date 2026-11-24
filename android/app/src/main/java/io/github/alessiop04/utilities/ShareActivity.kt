package io.github.alessiop04.utilities

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.tools.Links
import io.github.alessiop04.utilities.tools.SharedInput
import io.github.alessiop04.utilities.tools.ToolInfo
import io.github.alessiop04.utilities.tools.Tools
import io.github.alessiop04.utilities.ui.NotificationPermissionOnFirstJob
import io.github.alessiop04.utilities.ui.UtilitiesTheme
import io.github.alessiop04.utilities.util.AppState
import kotlinx.coroutines.launch

/** Testo condiviso da un'altra app: se contiene un link adatto a uno strumento, lo si usa in un pannello. */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val input = Links.firstUrl(text)?.let { SharedInput.Link(it) }
        val info = input?.let(Catalog::forInput)
        // Usarlo da qui equivale a sceglierlo: se era stato tolto dalla home ci torna.
        if (info != null && !Tools.isEnabled(info.id)) Tools.setEnabled(this, info.id, true)
        setContent { UtilitiesTheme { ShareSheet(input, info) } }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ShareSheet(input: SharedInput.Link?, info: ToolInfo?) {
        val scope = rememberCoroutineScope()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val tool = info?.let { Tools.tool(it.id) }
        NotificationPermissionOnFirstJob()

        fun close() {
            scope.launch { sheetState.hide() }.invokeOnCompletion { finish() }
        }

        // Strumento senza pannello rapido: si apre direttamente l'app.
        if (input != null && tool != null && !tool.hasQuickSheet) {
            LaunchedEffect(Unit) {
                startActivity(AppState.openIntent(this@ShareActivity, info.id, input.url))
                finish()
            }
            return
        }

        ModalBottomSheet(
            onDismissRequest = { finish() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            if (input == null || tool == null) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Niente da fare qui", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Per ora Utilities sa usare i link di YouTube («Scarica video») e le immagini («Testo da foto»).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = ::close, modifier = Modifier.fillMaxWidth()) { Text("Chiudi") }
                }
            } else {
                tool.QuickSheet(input, onDone = ::close)
            }
        }
    }
}
