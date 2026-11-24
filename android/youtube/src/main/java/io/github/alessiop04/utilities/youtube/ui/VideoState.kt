package io.github.alessiop04.utilities.youtube.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.alessiop04.utilities.util.Http
import io.github.alessiop04.utilities.youtube.engine.Extractor
import io.github.alessiop04.utilities.youtube.engine.Video
import kotlinx.coroutines.delay

sealed interface VideoState {
    data object Empty : VideoState
    data object Loading : VideoState
    data class Ready(val video: Video) : VideoState
    data class Failed(val message: String) : VideoState
}

class VideoLoader {
    var state by mutableStateOf<VideoState>(VideoState.Empty)
        internal set
    internal var attempt by mutableIntStateOf(0)

    fun retry() {
        attempt++
    }
}

/** Legge il video del link [url] (con una breve attesa, così si può finire di incollare/scrivere). */
@Composable
fun rememberVideo(url: String?): VideoLoader {
    val loader = remember { VideoLoader() }
    LaunchedEffect(url, loader.attempt) {
        if (url == null) {
            loader.state = VideoState.Empty
            return@LaunchedEffect
        }
        loader.state = VideoState.Loading
        delay(200)
        loader.state = try {
            VideoState.Ready(Extractor.load(url))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            VideoState.Failed(Http.describe(e))
        }
    }
    return loader
}
