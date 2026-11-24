package io.github.alessiop04.utilities.ocr

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.edit
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.ui.AppCard
import io.github.alessiop04.utilities.ui.AppIcons
import io.github.alessiop04.utilities.ui.GradientButton
import io.github.alessiop04.utilities.ui.Notice
import io.github.alessiop04.utilities.ui.ProgressLine
import io.github.alessiop04.utilities.ui.ToolBadge
import io.github.alessiop04.utilities.ui.ToolScaffold
import io.github.alessiop04.utilities.util.Format
import io.github.alessiop04.utilities.util.Http
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val info get() = Catalog.byId("ocr")!!

private sealed interface Phase {
    data object Empty : Phase
    data class Preparing(val progress: Float?) : Phase
    data object Reading : Phase
    data object Done : Phase
    data class Failed(val message: String) : Phase
}

@Composable
fun OcrScreen(initial: Uri?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("ocr", Context.MODE_PRIVATE) }
    var phase by remember { mutableStateOf<Phase>(Phase.Empty) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blocks by remember { mutableStateOf<List<Block>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var paragraphs by remember { mutableStateOf(prefs.getBoolean("paragraphs", false)) }
    var pendingPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
    var work by remember { mutableStateOf<Job?>(null) }

    fun load(uri: Uri) {
        work?.cancel()
        work = scope.launch {
            selected = emptySet()
            blocks = emptyList()
            phase = Phase.Reading
            try {
                val image = Recognizer.decode(context, uri)
                bitmap = image
                Recognizer.prepare(context) { phase = Phase.Preparing(it) }
                phase = Phase.Reading
                blocks = Recognizer.read(context, image)
                phase = Phase.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                phase = Phase.Failed(Http.describe(e))
            }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) pendingPhoto?.let(::load) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::load) }

    fun takePhoto() {
        val file = File(File(context.cacheDir, "ocr").apply { mkdirs() }, "foto-${System.currentTimeMillis()}.jpg")
        File(context.cacheDir, "ocr").listFiles()?.filter { it != file }?.forEach { it.delete() } // tiene solo l'ultima
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.ocr.files", file)
        pendingPhoto = uri
        try {
            camera.launch(uri)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Nessuna app fotocamera disponibile", Toast.LENGTH_SHORT).show()
        }
    }

    fun pick() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    LaunchedEffect(initial) { initial?.let(::load) }

    val shown = blocks.filterIndexed { i, _ -> selected.isEmpty() || i in selected }
    val text = if (paragraphs) TextLayout.asParagraphs(shown) else TextLayout.asLines(shown)

    ToolScaffold(
        info,
        onBack,
        actions = {
            if (bitmap != null) {
                IconButton(onClick = ::takePhoto) { Icon(AppIcons.Camera, contentDescription = "Nuova foto") }
                IconButton(onClick = ::pick) { Icon(AppIcons.Image, contentDescription = "Scegli dalla galleria") }
            }
        },
        bottomBar = {
            AnimatedVisibility(phase == Phase.Done && blocks.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                ActionBar(text)
            }
        },
    ) { padding ->
        val image = bitmap
        if (image == null) {
            Box(Modifier.padding(padding).fillMaxSize()) {
                EmptyState(
                    error = (phase as? Phase.Failed)?.message,
                    loading = phase !is Phase.Empty && phase !is Phase.Failed,
                    onCamera = ::takePhoto,
                    onGallery = ::pick,
                )
            }
        } else {
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PhotoWithBlocks(image, blocks, selected, phase, onToggle = { i -> selected = if (i in selected) selected - i else selected + i })
                when (val p = phase) {
                    is Phase.Failed -> Notice(title = "Non sono riuscito a leggere il testo", text = p.message, isError = true)
                    Phase.Done -> if (blocks.isEmpty()) {
                        Notice(title = "Nessun testo trovato", text = "Prova con una foto più nitida, dritta e ben illuminata.")
                    } else {
                        ResultCard(
                            text = text,
                            selectedCount = selected.size,
                            paragraphs = paragraphs,
                            onParagraphs = {
                                paragraphs = it
                                prefs.edit { putBoolean("paragraphs", it) }
                            },
                            onShowAll = { selected = emptySet() },
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun EmptyState(error: String?, loading: Boolean, onCamera: () -> Unit, onGallery: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(150.dp).clip(CircleShape).background(Brush.radialGradient(listOf(info.colors.last().copy(alpha = 0.22f), Color.Transparent))))
            ToolBadge(info, size = 88.dp)
        }
        Text("Leggi il testo da una foto", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            "Documenti, cartelli, scontrini, screenshot: il testo viene riconosciuto sul telefono, senza inviare le immagini a nessuno.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (error != null) Notice(text = error, isError = true)
        if (loading) CircularProgressIndicator(color = info.colors.last())
        Spacer(Modifier.height(4.dp))
        GradientButton("Scatta una foto", onClick = onCamera, colors = info.colors, icon = AppIcons.Camera, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp)) {
            Icon(AppIcons.Image, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Scegli dalla galleria", style = MaterialTheme.typography.labelLarge)
        }
        Text(
            "Puoi anche condividere un'immagine o uno screenshot con Utilities.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** La foto con i riquadri del testo trovato: toccandoli si sceglie cosa copiare. */
@Composable
private fun PhotoWithBlocks(image: Bitmap, blocks: List<Block>, selected: Set<Int>, phase: Phase, onToggle: (Int) -> Unit) {
    val accent = info.colors.last()
    val imageBitmap = remember(image) { image.asImageBitmap() }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .heightIn(max = 420.dp)
                .aspectRatio(image.width.toFloat() / image.height)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            Image(imageBitmap, contentDescription = "Foto analizzata", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            Canvas(
                Modifier.fillMaxSize().pointerInput(blocks) {
                    detectTapGestures { tap ->
                        val scale = size.width.toFloat() / image.width
                        val x = tap.x / scale
                        val y = tap.y / scale
                        blocks.indexOfFirst { x >= it.left - 12 && x <= it.right + 12 && y >= it.top - 12 && y <= it.bottom + 12 }
                            .takeIf { it >= 0 }?.let(onToggle)
                    }
                },
            ) {
                val scale = size.width / image.width
                blocks.forEachIndexed { i, b ->
                    val on = i in selected
                    val topLeft = Offset(b.left * scale - 4, b.top * scale - 4)
                    val boxSize = Size((b.right - b.left) * scale + 8, (b.bottom - b.top) * scale + 8)
                    val radius = CornerRadius(6.dp.toPx())
                    drawRoundRect(accent.copy(alpha = if (on) 0.35f else 0.14f), topLeft, boxSize, radius)
                    drawRoundRect(accent.copy(alpha = if (on) 1f else 0.7f), topLeft, boxSize, radius, style = Stroke(if (on) 2.5.dp.toPx() else 1.5.dp.toPx()))
                }
            }
            val busy = phase is Phase.Reading || phase is Phase.Preparing
            AnimatedVisibility(busy, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                        val preparing = phase as? Phase.Preparing
                        if (preparing?.progress != null) {
                            ProgressLine(preparing.progress, Color.White, Modifier.width(180.dp))
                        } else {
                            CircularProgressIndicator(color = Color.White)
                        }
                        Text(
                            if (preparing != null) {
                                "Preparo il riconoscimento del testo (solo la prima volta)" +
                                    (preparing.progress?.let { " · " + Format.percent(it) } ?: "…")
                            } else {
                                "Leggo il testo…"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(text: String, selectedCount: Int, paragraphs: Boolean, onParagraphs: (Boolean) -> Unit, onShowAll: () -> Unit) {
    AppCard {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (selectedCount == 0) "Tutto il testo" else "Parti scelte: $selectedCount", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (selectedCount == 0) "Tocca i riquadri sulla foto per sceglierne solo una parte" else "Tocca altri riquadri o mostra tutto",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selectedCount > 0) TextButton(onClick = onShowAll) { Text("Tutto") }
        }
        Row(
            Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onParagraphs(!paragraphs) }
                .background(if (paragraphs) info.colors.last().copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Wrap, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (paragraphs) info.colors.last() else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text(
                if (paragraphs) "Testo continuo" else "Righe come nella foto",
                style = MaterialTheme.typography.labelLarge,
                color = if (paragraphs) info.colors.last() else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SelectionContainer {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun ActionBar(text: String) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GradientButton(
                if (copied) "Copiato" else "Copia il testo",
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText("Testo dalla foto", text))
                    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Testo copiato", Toast.LENGTH_SHORT).show()
                    copied = true
                },
                colors = info.colors,
                icon = if (copied) AppIcons.Check else AppIcons.Copy,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(send, "Condividi il testo"))
            }, modifier = Modifier.size(56.dp)) {
                Icon(AppIcons.Share, contentDescription = "Condividi")
            }
        }
    }
}
