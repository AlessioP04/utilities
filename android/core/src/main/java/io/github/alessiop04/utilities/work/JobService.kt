package io.github.alessiop04.utilities.work

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tiene vivi i [Jobs] in corso (servizio in primo piano) e ne mostra l'avanzamento in notifica. */
class JobService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            Jobs.cancel(intent.getIntExtra(EXTRA_ID, -1))
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this,
            Notifications.ID_JOBS,
            Notifications.progress(this, Jobs.jobs.value),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (!observing) {
            observing = true
            scope.launch {
                // StateFlow: durante l'attesa qui sotto gli stati intermedi si saltano, conta solo l'ultimo
                Jobs.jobs.collect { jobs ->
                    if (jobs.none { it.state == Jobs.State.RUNNING }) {
                        ServiceCompat.stopForeground(this@JobService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        observing = false
                        cancel()
                    } else {
                        Notifications.post(this@JobService, Notifications.ID_JOBS, Notifications.progress(this@JobService, jobs))
                        delay(800) // al massimo poco più di un aggiornamento al secondo
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Android 15+: i servizi "dataSync" hanno un tetto di 6 ore al giorno. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Jobs.cancelAll()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_CANCEL = "cancel"
        private const val EXTRA_ID = "id"

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, JobService::class.java))

        fun cancelIntent(context: Context, id: Int): PendingIntent = PendingIntent.getService(
            context,
            id,
            Intent(context, JobService::class.java).setAction(ACTION_CANCEL).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
