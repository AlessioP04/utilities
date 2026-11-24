package io.github.alessiop04.utilities.work

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.alessiop04.utilities.core.R
import io.github.alessiop04.utilities.tools.Catalog
import io.github.alessiop04.utilities.util.AppState

object Notifications {
    private const val CH_JOBS = "jobs"
    private const val CH_DONE = "done"
    const val ID_JOBS = 1

    fun ensureChannels(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CH_JOBS, "Lavori in corso", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Avanzamento di download e altre operazioni lunghe" },
                NotificationChannel(CH_DONE, "Lavori completati", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Avviso quando un download finisce mentre non stai usando l'app" },
            ),
        )
    }

    /** Il permesso c'è solo da Android 13: prima le notifiche sono consentite salvo che l'utente le spenga. */
    fun canPost(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    /** Mostra una notifica se l'utente lo consente (altrimenti niente, senza errori). */
    fun post(context: Context, id: Int, notification: Notification) {
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // permesso revocato nel frattempo
        }
    }

    /** Notifica fissa del servizio: riassume i lavori in corso. */
    fun progress(context: Context, jobs: List<Jobs.Job>): Notification {
        ensureChannels(context)
        val running = jobs.filter { it.state == Jobs.State.RUNNING }
        val builder = NotificationCompat.Builder(context, CH_JOBS)
            .setSmallIcon(R.drawable.ic_stat_utilities)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context, running.firstOrNull()?.toolId))
        when (running.size) {
            0 -> builder.setContentTitle("Quasi fatto…")
            1 -> {
                val job = running[0]
                builder.setContentTitle(job.title).setContentText(job.status)
                builder.addAction(0, "Annulla", JobService.cancelIntent(context, job.id))
            }
            else -> builder.setContentTitle("${running.size} lavori in corso").setContentText(running.joinToString(" · ") { it.title })
        }
        val known = running.mapNotNull { it.progress }
        if (running.isNotEmpty()) {
            if (known.size == running.size) builder.setProgress(1000, (known.average() * 1000).toInt(), false)
            else builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    /** Esito di un lavoro finito mentre l'utente non è nell'app. */
    fun jobFinished(context: Context, job: Jobs.Job) {
        if (!canPost(context) || job.state == Jobs.State.CANCELLED) return
        ensureChannels(context)
        val result = job.result
        val builder = NotificationCompat.Builder(context, CH_DONE)
            .setSmallIcon(R.drawable.ic_stat_utilities)
            .setAutoCancel(true)
        if (job.state == Jobs.State.DONE && result != null) {
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(result.uri, result.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            builder.setContentTitle(result.message).setContentText(job.title)
                .setContentIntent(PendingIntent.getActivity(context, job.id, view, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            builder.setContentTitle("Non riuscito: ${job.title}").setContentText(job.error)
                .setStyle(NotificationCompat.BigTextStyle().bigText(job.error))
                .setContentIntent(openApp(context, job.toolId))
        }
        post(context, 1000 + job.id, builder.build())
    }

    private fun openApp(context: Context, toolId: String?): PendingIntent {
        val intent = AppState.openIntent(context, Catalog.byId(toolId)?.id)
        return PendingIntent.getActivity(context, toolId.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
