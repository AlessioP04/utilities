package io.github.alessiop04.utilities.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.alessiop04.utilities.work.Jobs
import io.github.alessiop04.utilities.work.Notifications

/**
 * Al primo lavoro lungo (es. un download) chiede il permesso per le notifiche, così l'avanzamento resta
 * visibile anche fuori dall'app. Lo chiede una volta sola: se l'utente rifiuta tutto funziona lo stesso.
 */
@Composable
fun NotificationPermissionOnFirstJob() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val jobs by Jobs.jobs.collectAsStateWithLifecycle()
    val running = jobs.any { it.state == Jobs.State.RUNNING }
    val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    // Conta come "chiesto" solo se l'utente ha risposto: il pannello rapido può chiudersi prima
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        prefs.edit { putBoolean("asked_notifications", true) }
    }
    LaunchedEffect(running) {
        if (!running || Notifications.canPost(context)) return@LaunchedEffect
        if (prefs.getBoolean("asked_notifications", false)) return@LaunchedEffect
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
