package io.github.alessiop04.utilities.youtube.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.ui.AppIcons
import io.github.alessiop04.utilities.ui.GradientButton
import io.github.alessiop04.utilities.ui.Notice
import io.github.alessiop04.utilities.util.AppState
import io.github.alessiop04.utilities.util.Format
import io.github.alessiop04.utilities.youtube.engine.Downloads
import io.github.alessiop04.utilities.youtube.engine.Formats
import io.github.alessiop04.utilities.youtube.engine.Video
import io.github.alessiop04.utilities.youtube.engine.YoutubePrefs

/** Pannello che compare sopra YouTube quando si condivide un video con Utilities. */
@Composable
fun QuickSheet(url: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val loader = rememberVideo(url)
    val info = Catalog.byId(Downloads.TOOL_ID)!!

    fun openApp() {
        context.startActivity(AppState.openIntent(context, Downloads.TOOL_ID, url))
        onDone()
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AnimatedContent(loader.state, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(100)) }, label = "sheet") { state ->
            when (state) {
                is VideoState.Ready -> Ready(state.video, info.colors, onStarted = {
                    toast(context, "Download avviato: lo segui nelle notifiche")
                    onDone()
                })
                is VideoState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Notice(title = "Non riesco a leggere il video", text = state.message, isError = true)
                    Row {
                        TextButton(onClick = loader::retry) { Text("Riprova") }
                        TextButton(onClick = onDone) { Text("Chiudi") }
                    }
                }
                else -> Row(
                    Modifier.fillMaxWidth().height(120.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = info.colors.last())
                    Spacer(Modifier.width(16.dp))
                    Text("Leggo il video…", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        TextButton(onClick = ::openApp, modifier = Modifier.align(Alignment.CenterHorizontally), contentPadding = PaddingValues(horizontal = 12.dp)) {
            Text("Apri Utilities")
        }
    }
}

@Composable
private fun Ready(video: Video, colors: List<androidx.compose.ui.graphics.Color>, onStarted: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { YoutubePrefs(context) }
    var selected by remember(video) { mutableStateOf(prefs.defaultChoice(video)) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(132.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(12.dp))) {
                Thumbnail(video.thumbnail, Modifier.fillMaxSize(), maxWidth = 480)
                if (video.durationSeconds > 0) DurationPill(video.durationSeconds, Modifier.align(Alignment.BottomEnd).padding(6.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (video.author.isNotEmpty()) {
                    Text(video.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        FormatPicker(
            video = video,
            selected = selected,
            onSelect = { selected = it },
            colors = colors,
            defaultVideo = { Formats.defaultVideo(video.videoChoices, prefs.height) },
            defaultAudio = { video.audioChoices.firstOrNull { it.output == prefs.audioOutput } ?: video.audioChoices.firstOrNull() },
            compact = true,
        )
        val choice = selected
        GradientButton(
            text = "Scarica" + (choice?.size?.takeIf { it > 0 }?.let { " · " + Format.bytes(it) } ?: ""),
            onClick = {
                if (choice != null) {
                    prefs.remember(choice, video)
                    Downloads.start(context, video, choice)
                    onStarted()
                }
            },
            colors = colors,
            icon = AppIcons.Download,
            enabled = choice != null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
