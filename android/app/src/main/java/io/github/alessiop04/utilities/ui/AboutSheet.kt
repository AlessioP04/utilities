package io.github.alessiop04.utilities.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.alessiop04.utilities.BuildConfig
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.tools.Releases
import io.github.alessiop04.utilities.tools.Tools
import io.github.alessiop04.utilities.tools.Updates
import kotlinx.coroutines.launch

/** Informazioni sull'app: versione e aggiornamenti, strumenti nella home, link al progetto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by Tools.enabled.collectAsStateWithLifecycle()
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Updates.Check?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppMark(56.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Utilities", style = MaterialTheme.typography.titleLarge)
                    Text("Versione ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            OutlinedButton(
                onClick = {
                    checking = true
                    scope.launch {
                        result = Updates.check(context, force = true)
                        checking = false
                    }
                },
                enabled = !checking,
            ) {
                if (checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(AppIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Controlla aggiornamenti")
            }
            when (val r = result) {
                Updates.Check.UpToDate -> Text("Hai già l'ultima versione.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Updates.Check.Failed -> Text("Controllo non riuscito: sei connesso a internet?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                is Updates.Check.Available -> Notice(
                    title = "Disponibile la versione ${r.release.version}",
                    text = "Scaricala e aprila: si installa sopra questa, senza perdere niente.",
                    action = {
                        TextButton(onClick = { Updates.download(context, r.release.version) }, contentPadding = PaddingValues(0.dp)) {
                            Text("Scarica")
                        }
                    },
                )
                null -> Unit
            }

            SectionLabel("Strumenti nella home", Modifier.padding(top = 8.dp))
            for (info in Catalog.tools) {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { Tools.setEnabled(context, info.id, info.id !in enabled) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolBadge(info, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(info.title, style = MaterialTheme.typography.bodyLarge)
                        Text(info.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = info.id in enabled, onCheckedChange = { Tools.setEnabled(context, info.id, it) })
                }
            }

            SectionLabel("Progetto", Modifier.padding(top = 8.dp))
            LinkRow(AppIcons.External, "Codice sorgente e novità") {
                context.startActivity(Intent(Intent.ACTION_VIEW, Releases.pageUrl.toUri()))
            }
            LinkRow(AppIcons.Sparkle, "Idee per i prossimi strumenti") {
                context.startActivity(Intent(Intent.ACTION_VIEW, "${Releases.pageUrl}/blob/main/IDEE.md".toUri()))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Software libero (licenza GPLv3). Il download dei video usa NewPipeExtractor; " +
                    "il riconoscimento del testo usa ML Kit di Google e avviene sul telefono, senza inviare le foto.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
