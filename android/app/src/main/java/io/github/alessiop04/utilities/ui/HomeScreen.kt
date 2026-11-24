package io.github.alessiop04.utilities.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.alessiop04.utilities.R
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.tools.ToolInfo
import io.github.alessiop04.utilities.tools.Tools
import io.github.alessiop04.utilities.tools.Updates
import io.github.alessiop04.utilities.work.Jobs
import java.time.LocalTime

/** I colori dell'app (quelli dell'icona). */
val BrandColors = listOf(Color(0xFF3F35C8), Color(0xFF7C4DFF))

@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val enabled by Tools.enabled.collectAsStateWithLifecycle()
    val new by Tools.new.collectAsStateWithLifecycle()
    val update by Updates.available.collectAsStateWithLifecycle()
    val jobs by Jobs.jobs.collectAsStateWithLifecycle()
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val mine = Catalog.tools.filter { it.id in enabled }
    val others = Catalog.tools.filter { it.id !in enabled }

    LaunchedEffect(Unit) { Updates.check(context) }

    val bars = WindowInsets.systemBars.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = bars.calculateTopPadding() + 8.dp, bottom = bars.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") { Header(onInfo = { showAbout = true }) }

        update?.let { release ->
            item(key = "update") { UpdateBanner(release.version, onDownload = { Updates.download(context, release.version) }) }
        }

        if (mine.isEmpty()) {
            item(key = "welcome") { WelcomeCard() }
        } else {
            item(key = "mine") { SectionLabel("I tuoi strumenti") }
            items(mine.chunked(2), key = { row -> row.joinToString { it.id } }) { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (info in row) {
                        val running = jobs.filter { it.toolId == info.id && it.state == Jobs.State.RUNNING }
                        ToolTile(info, running, onClick = { onOpen(info.id) }, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        if (others.isNotEmpty()) {
            item(key = "add") { SectionLabel(if (mine.isEmpty()) "Scegli da dove iniziare" else "Aggiungi strumenti") }
            items(others, key = { it.id }) { info ->
                CatalogCard(
                    info = info,
                    isNew = info.id in new,
                    onAdd = { Tools.setEnabled(context, info.id, true) },
                )
            }
        }

        item(key = "footer") {
            Text(
                "Nuovi strumenti arrivano con gli aggiornamenti: li trovi qui e scegli tu se aggiungerli.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 16.dp, end = 16.dp),
            )
        }
    }

    if (showAbout) AboutSheet(onDismiss = { showAbout = false })
}

@Composable
private fun Header(onInfo: () -> Unit) {
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> "Buongiorno"
            in 12..17 -> "Buon pomeriggio"
            else -> "Buonasera"
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(greeting, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Utilities", style = MaterialTheme.typography.displaySmall)
        }
        FilledTonalIconButton(onClick = onInfo) { Icon(AppIcons.Info, contentDescription = "Informazioni e strumenti") }
    }
}

@Composable
private fun WelcomeCard() {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(BrandColors))
            .padding(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(AppIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            Text("La tua cassetta degli attrezzi", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
                "Aggiungi gli strumenti che ti servono: compariranno qui, pronti all'uso.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun UpdateBanner(version: String, onDownload: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(BrandColors))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Nuova versione $version", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                "Scaricala e aprila: si installa sopra questa, senza perdere niente.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            "Scarica",
            color = BrandColors[0],
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .clickable(onClick = onDownload)
                .padding(horizontal = 18.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun ToolTile(info: ToolInfo, running: List<Jobs.Job>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                ToolBadge(info, size = 52.dp)
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(running.isNotEmpty()) { ActivityPill(running, info.colors.last()) }
            }
            Spacer(Modifier.height(26.dp))
            Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(
                info.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Piccola etichetta "sta lavorando": avanzamento medio e numero di lavori. */
@Composable
private fun ActivityPill(running: List<Jobs.Job>, color: Color) {
    val known = running.mapNotNull { it.progress }
    Row(
        Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (known.size == running.size && known.isNotEmpty()) {
            CircularProgressIndicator(
                progress = { known.average().toFloat() },
                modifier = Modifier.size(14.dp),
                color = color,
                strokeWidth = 2.dp,
                trackColor = color.copy(alpha = 0.2f),
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = color, strokeWidth = 2.dp)
        }
        Text("${running.size}", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun CatalogCard(info: ToolInfo, isNew: Boolean, onAdd: () -> Unit) {
    AppCard {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                ToolBadge(info, size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(info.title, style = MaterialTheme.typography.titleMedium)
                        if (isNew) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Nuovo",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.clip(CircleShape).background(Brush.linearGradient(info.colors)).padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(info.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row {
                Spacer(Modifier.weight(1f))
                GradientButton("Aggiungi", onClick = onAdd, colors = info.colors, icon = AppIcons.Plus, compact = true)
            }
        }
    }
}

/** Il logo dell'app (stessi livelli dell'icona). */
@Composable
fun AppMark(size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(BrandColors)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.requiredSize(size * 1.5f))
    }
}
