package io.github.alessiop04.utilities.work

import android.content.Context
import android.net.Uri
import android.util.Log
import io.github.alessiop04.utilities.util.AppState
import io.github.alessiop04.utilities.util.Http
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Job as CoroutineJob

/**
 * Lavori lunghi degli strumenti (es. download): continuano anche se si esce dall'app, con una notifica
 * di avanzamento ([JobService]). Gli strumenti ne leggono lo stato da [jobs] per mostrarlo nelle loro schermate.
 */
object Jobs {
    enum class State { RUNNING, DONE, FAILED, CANCELLED }

    data class Job(
        val id: Int,
        val toolId: String,
        val title: String,
        val status: String,
        val progress: Float?,
        val state: State,
        val result: Result? = null,
        val error: String? = null,
        /** Dati liberi dello strumento (es. la miniatura del video). */
        val tag: String? = null,
    )

    /** Esito: il file prodotto, da aprire toccando la notifica. */
    data class Result(val uri: Uri, val mime: String, val message: String)

    class Progress internal constructor(private val id: Int) {
        fun update(status: String, progress: Float? = null) = Jobs.update(id) { it.copy(status = status, progress = progress) }
    }

    private val ids = AtomicInteger(1)
    private val _jobs = MutableStateFlow<List<Job>>(emptyList())
    val jobs: StateFlow<List<Job>> = _jobs
    private val handles = ConcurrentHashMap<Int, CoroutineJob>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(context: Context, toolId: String, title: String, tag: String? = null, work: suspend (Progress) -> Result): Int {
        val app = context.applicationContext
        val id = ids.getAndIncrement()
        _jobs.update { it + Job(id, toolId, title, "In attesa…", null, State.RUNNING, tag = tag) }
        val handle = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = work(Progress(id))
                update(id) { it.copy(state = State.DONE, result = result, progress = 1f, status = result.message) }
            } catch (_: CancellationException) {
                update(id) { it.copy(state = State.CANCELLED, status = "Annullato") }
            } catch (e: Throwable) {
                Log.w("Jobs", "lavoro \"$title\" fallito", e)
                val message = Http.describe(e)
                update(id) { it.copy(state = State.FAILED, error = message, status = message) }
            } finally {
                handles.remove(id)
            }
            if (!AppState.isForeground) _jobs.value.firstOrNull { it.id == id }?.let { Notifications.jobFinished(app, it) }
        }
        handles[id] = handle
        handle.start()
        JobService.start(app)
        return id
    }

    fun cancel(id: Int) {
        handles[id]?.cancel()
    }

    fun cancelAll() = handles.values.forEach { it.cancel() }

    /** Toglie dall'elenco un lavoro finito. */
    fun dismiss(id: Int) = _jobs.update { list -> list.filterNot { it.id == id && it.state != State.RUNNING } }

    private fun update(id: Int, change: (Job) -> Job) = _jobs.update { list -> list.map { if (it.id == id) change(it) else it } }
}
