package io.github.alessiop04.utilities.youtube.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.tools.Links
import io.github.alessiop04.utilities.ui.AppCard
import io.github.alessiop04.utilities.ui.AppIcons
import io.github.alessiop04.utilities.ui.GradientButton
import io.github.alessiop04.utilities.ui.Notice
import io.github.alessiop04.utilities.ui.ProgressLine
import io.github.alessiop04.utilities.ui.SectionLabel
import io.github.alessiop04.utilities.ui.ToolBadge
import io.github.alessiop04.utilities.ui.ToolScaffold
import io.github.alessiop04.utilities.util.Format
import io.github.alessiop04.utilities.work.Jobs
import io.github.alessiop04.utilities.youtube.engine.Choice
import io.github.alessiop04.utilities.youtube.engine.Downloads
import io.github.alessiop04.utilities.youtube.engine.Formats
import io.github.alessiop04.utilities.youtube.engine.History
import io.github.alessiop04.utilities.youtube.engine.MediaStoreFiles
import io.github.alessiop04.utilities.youtube.engine.Saved
import io.github.alessiop04.utilities.youtube.engine.Video
import io.github.alessiop04.utilities.youtube.engine.YoutubePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val info get() = Catalog.byId(Downloads.TOOL_ID)!!

@Composable
fun YoutubeScreen(initialUrl: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var text by rememberSaveable { mutableStateOf(initialUrl.orEmpty()) }
    val url = remember(text) { Links.firstUrl(text) }
    val loader = rememberVideo(url)
    val jobs by Jobs.jobs.collectAsStateWithLifecycle()
    val history by History.items.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<Saved?>(null) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { History.load(context) } }

    val active = jobs.filter { it.toolId == Downloads.TOOL_ID && it.state != Jobs.State.DONE && it.state != Jobs.State.CANCELLED }

    ToolScaffold(info, onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "input") {
                LinkField(
                    text = text,
                    onChange = { text = it },
                    onPaste = { pasteFromClipboard(context)?.let { text = it } ?: toast(context, "Gli appunti sono vuoti") },
                    onDone = { focus.clearFocus() },
                )
            }

            item(key = "video") {
                AnimatedContent(loader.state, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "video") { state ->
                    when (state) {
                        VideoState.Empty -> if (history.isNullOrEmpty() && active.isEmpty()) HowTo() else Spacer(Modifier.height(0.dp))
                        VideoState.Loading -> LoadingCard()
                        is VideoState.Failed -> Notice(
                            title = "Non riesco a leggere il video",
                            text = state.message,
                            isError = true,
                            action = { TextButton(onClick = loader::retry, contentPadding = PaddingValues(0.dp)) { Text("Riprova") } },
                        )
                        is VideoState.Ready -> VideoCard(state.video, onStarted = {
                            focus.clearFocus()
                            toast(context, "Download avviato")
                        })
                    }
                }
            }

            if (active.isNotEmpty()) {
                item(key = "active") { SectionLabel("In corso") }
                items(active, key = { "job${it.id}" }) { job -> JobRow(job) }
            }

            val saved = history.orEmpty()
            if (saved.isNotEmpty()) {
                item(key = "saved") { SectionLabel("Scaricati") }
                items(saved, key = { "saved${it.id}" }) { item ->
                    SavedRow(
                        item,
                        onOpen = { open(context, item) },
                        onShare = { share(context, item) },
                        onDelete = { deleting = item },
                    )
                }
            }
        }
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Eliminare il file?") },
            text = { Text("«${item.title}» verrà cancellato dal telefono.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    MediaStoreFiles.delete(context, item.uri)
                    History.remove(context, item)
                }) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = {
                    deleting = null
                    History.remove(context, item)
                }) { Text("Togli solo dall'elenco") }
            },
        )
    }
}

@Composable
private fun LinkField(text: String, onChange: (String) -> Unit, onPaste: () -> Unit, onDone: () -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Incolla il link del video") },
        leadingIcon = { Icon(AppIcons.Link, contentDescription = null) },
        trailingIcon = {
            if (text.isEmpty()) {
                FilledTonalButton(onClick = onPaste, modifier = Modifier.padding(end = 6.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(AppIcons.Paste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Incolla")
                }
            } else {
                IconButton(onClick = { onChange("") }) { Icon(AppIcons.Close, contentDescription = "Cancella") }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
    )
}

@Composable
private fun HowTo() {
    AppCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToolBadge(info, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text("Come si usa", style = MaterialTheme.typography.titleMedium)
            }
            Step(1, "Su YouTube tocca Condividi sotto il video.")
            Step(2, "Scegli Utilities: compare un pannello sopra YouTube, senza uscire dall'app.")
            Step(3, "Oppure scegli «Copia link» e incollalo qui sopra.")
            Text(
                "I video vanno in galleria (album «Utilities»), gli audio nella cartella Music/Utilities.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(info.colors.last().copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) { Text("$n", style = MaterialTheme.typography.labelMedium, color = info.colors.last()) }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun LoadingCard() {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.35f, 0.8f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "alpha",
    )
    AppCard {
        Box(Modifier.fillMaxWidth().aspectRatio(16 / 9f).alpha(pulse).background(MaterialTheme.colorScheme.surfaceVariant))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(0.85f).height(18.dp).alpha(pulse).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
            Box(Modifier.fillMaxWidth(0.4f).height(14.dp).alpha(pulse).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
            Text("Leggo il video…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VideoCard(video: Video, onStarted: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { YoutubePrefs(context) }
    var selected by remember(video) { mutableStateOf(prefs.defaultChoice(video)) }
    AppCard {
        Box(Modifier.fillMaxWidth().aspectRatio(16 / 9f)) {
            Thumbnail(video.thumbnail, Modifier.fillMaxSize(), maxWidth = 1080)
            if (video.durationSeconds > 0) DurationPill(video.durationSeconds, Modifier.align(Alignment.BottomEnd).padding(10.dp))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (video.author.isNotEmpty()) {
                    Text(video.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FormatPicker(
                video = video,
                selected = selected,
                onSelect = { selected = it },
                colors = info.colors,
                defaultVideo = { Formats.defaultVideo(video.videoChoices, prefs.height) },
                defaultAudio = { video.audioChoices.firstOrNull { it.output == prefs.audioOutput } ?: video.audioChoices.firstOrNull() },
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
                colors = info.colors,
                icon = AppIcons.Download,
                enabled = choice != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun DurationPill(seconds: Long, modifier: Modifier = Modifier) {
    Text(
        Format.duration(seconds),
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun JobRow(job: Jobs.Job) {
    AppCard {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumbnail(job.tag, Modifier.width(88.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(10.dp)), maxWidth = 360)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(job.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (job.state == Jobs.State.RUNNING) {
                    ProgressLine(job.progress, info.colors.last())
                    Text(job.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(job.error ?: job.status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            IconButton(onClick = { if (job.state == Jobs.State.RUNNING) Jobs.cancel(job.id) else Jobs.dismiss(job.id) }) {
                Icon(AppIcons.Close, contentDescription = if (job.state == Jobs.State.RUNNING) "Annulla" else "Chiudi")
            }
        }
    }
}

@Composable
private fun SavedRow(item: Saved, onOpen: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    AppCard(onClick = onOpen) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(88.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(10.dp))) {
                Thumbnail(item.thumbnail?.path, Modifier.fillMaxSize(), maxWidth = 360)
                Box(
                    Modifier.align(Alignment.Center).size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (item.isVideo) AppIcons.Play else AppIcons.Music, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(if (item.isVideo) "Video" else "Audio", item.quality.ifEmpty { null }, item.size.takeIf { it > 0 }?.let(Format::bytes)).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onShare) { Icon(AppIcons.Share, contentDescription = "Condividi", modifier = Modifier.size(20.dp)) }
            IconButton(onClick = onDelete) { Icon(AppIcons.Trash, contentDescription = "Elimina", modifier = Modifier.size(20.dp)) }
        }
    }
}

private fun pasteFromClipboard(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    return clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
}

private fun open(context: Context, item: Saved) {
    if (!MediaStoreFiles.exists(context, item.uri)) {
        toast(context, "Il file non c'è più: l'ho tolto dall'elenco")
        History.remove(context, item)
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(item.uri, item.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (_: ActivityNotFoundException) {
        toast(context, "Nessuna app per aprire questo file")
    }
}

private fun share(context: Context, item: Saved) {
    val send = Intent(Intent.ACTION_SEND).setType(item.mime).putExtra(Intent.EXTRA_STREAM, item.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, item.title))
}

// contesto dell'app: il messaggio resta visibile anche se il pannello rapido si chiude subito
internal fun toast(context: Context, text: String) = Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
