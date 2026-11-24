package io.github.alessiop04.utilities.youtube.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.alessiop04.utilities.ui.AppIcons
import io.github.alessiop04.utilities.util.Format
import io.github.alessiop04.utilities.youtube.engine.Choice
import io.github.alessiop04.utilities.youtube.engine.Video

/** Scelta tra video e solo audio, e della qualità. */
@Composable
fun FormatPicker(
    video: Video,
    selected: Choice?,
    onSelect: (Choice) -> Unit,
    colors: List<Color>,
    defaultVideo: () -> Choice?,
    defaultAudio: () -> Choice?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val audioMode = selected is Choice.Audio
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (video.videoChoices.isNotEmpty() && video.audioChoices.isNotEmpty()) {
            Segmented(
                left = "Video",
                right = "Solo audio",
                rightSelected = audioMode,
                onChange = { audio -> (if (audio) defaultAudio() else defaultVideo())?.let(onSelect) },
            )
        }
        if (!audioMode) {
            if (compact) {
                // Fila scorrevole che porta in vista la qualità selezionata (es. 720p con 2160p/1440p a sinistra)
                val list = rememberLazyListState()
                LaunchedEffect(selected) {
                    val index = video.videoChoices.indexOf(selected)
                    if (index > 0) list.animateScrollToItem((index - 1).coerceAtLeast(0))
                }
                LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(video.videoChoices, key = { it.key }) { choice ->
                        QualityChip(choice.label, choice.size, choice == selected, colors) { onSelect(choice) }
                    }
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    video.videoChoices.forEach { choice ->
                        QualityChip(choice.label, choice.size, choice == selected, colors) { onSelect(choice) }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                video.audioChoices.forEach { choice ->
                    AudioOption(choice, choice == selected, colors) { onSelect(choice) }
                }
            }
        }
    }
}

@Composable
private fun Segmented(left: String, right: String, rightSelected: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
    ) {
        for ((index, label) in listOf(left, right).withIndex()) {
            val active = (index == 1) == rightSelected
            val background by animateColorAsState(
                if (active) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
                label = "segment",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(background)
                    .clickable(role = Role.Tab) { onChange(index == 1) },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (index == 0) AppIcons.Video else AppIcons.Music,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityChip(label: String, size: Long, selected: Boolean, colors: List<Color>, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .widthIn(min = 84.dp)
            .clip(shape)
            .background(if (selected) Brush.linearGradient(colors) else SolidColor(MaterialTheme.colorScheme.surfaceContainerLowest))
            .border(BorderStroke(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant), shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
        if (size > 0) {
            Text(
                Format.bytes(size),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AudioOption(choice: Choice.Audio, selected: Boolean, colors: List<Color>, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Brush.linearGradient(colors) else SolidColor(MaterialTheme.colorScheme.outlineVariant)), shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(choice.label, style = MaterialTheme.typography.titleSmall)
            Text(
                choice.detail + (if (choice.size > 0) " · " + Format.bytes(choice.size) else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) Brush.linearGradient(colors) else SolidColor(Color.Transparent))
                .border(BorderStroke(if (selected) 0.dp else 2.dp, MaterialTheme.colorScheme.outline), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(AppIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}
