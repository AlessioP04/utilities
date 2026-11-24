package io.github.alessiop04.utilities

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.tools.SharedInput
import io.github.alessiop04.utilities.tools.Tools
import io.github.alessiop04.utilities.ui.HomeScreen
import io.github.alessiop04.utilities.ui.NotificationPermissionOnFirstJob
import io.github.alessiop04.utilities.ui.UtilitiesTheme
import io.github.alessiop04.utilities.util.AppState

class MainActivity : ComponentActivity() {
    private sealed interface Route {
        data object Home : Route
        data class Tool(val id: String, val input: SharedInput?, val nonce: Long = System.nanoTime()) : Route
    }

    private var route by mutableStateOf<Route>(Route.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent { UtilitiesTheme { Surface(color = MaterialTheme.colorScheme.background) { Root() } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Apre lo strumento richiesto da notifiche, condivisioni e pannello rapido. */
    private fun handle(intent: Intent) {
        val input: SharedInput? = when {
            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { SharedInput.Image(it) }
            intent.getStringExtra(AppState.EXTRA_LINK) != null -> SharedInput.Link(intent.getStringExtra(AppState.EXTRA_LINK)!!)
            else -> null
        }
        val info = Catalog.byId(intent.getStringExtra(AppState.EXTRA_TOOL)) ?: input?.let(Catalog::forInput) ?: return
        // Se l'utente usa uno strumento tolto dalla home (es. condividendo un'immagine), lo si rimette.
        if (!Tools.isEnabled(info.id)) Tools.setEnabled(this, info.id, true)
        route = Route.Tool(info.id, input)
    }

    @Composable
    private fun Root() {
        NotificationPermissionOnFirstJob()
        BackHandler(enabled = route is Route.Tool) { route = Route.Home }

        AnimatedContent(
            targetState = route,
            transitionSpec = {
                if (targetState is Route.Tool) {
                    (slideInHorizontally(tween(320)) { it / 4 } + fadeIn(tween(320))) togetherWith
                        (scaleOut(tween(320), targetScale = 0.96f) + fadeOut(tween(200)))
                } else {
                    (scaleIn(tween(320), initialScale = 0.96f) + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(280)) { it / 4 } + fadeOut(tween(200)))
                }
            },
            label = "route",
        ) { current ->
            when (current) {
                Route.Home -> HomeScreen(onOpen = { route = Route.Tool(it, null) })
                is Route.Tool -> Tools.tool(current.id)?.Screen(current.input, onBack = { route = Route.Home })
            }
        }
    }
}
