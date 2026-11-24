package io.github.alessiop04.utilities.tools

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import androidx.core.net.toUri
import io.github.alessiop04.utilities.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Nuove versioni dell'app: controllo su GitHub all'apertura (al massimo ogni 6 ore, o a richiesta).
 * Se ce n'è una, la home mostra un banner che scarica il nuovo APK dal browser.
 */
object Updates {
    private val _available = MutableStateFlow<Releases.Release?>(null)
    val available: StateFlow<Releases.Release?> = _available

    sealed interface Check {
        data object UpToDate : Check
        data class Available(val release: Releases.Release) : Check
        data object Failed : Check
    }

    /** Ripristina l'ultimo esito noto, così il banner c'è anche senza rete. */
    fun restore(context: Context) {
        val prefs = prefs(context)
        val version = prefs.getString(KEY_VERSION, null) ?: return
        if (Versions.isNewer(version, BuildConfig.VERSION_NAME)) {
            _available.value = Releases.Release(version, prefs.getString(KEY_NOTES, "").orEmpty())
        }
    }

    suspend fun check(context: Context, force: Boolean = false): Check = withContext(Dispatchers.IO) {
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong(KEY_LAST_CHECK, 0) < SIX_HOURS) {
            return@withContext _available.value?.let { Check.Available(it) } ?: Check.UpToDate
        }
        try {
            val latest = Releases.latest()
            prefs.edit {
                putLong(KEY_LAST_CHECK, now)
                putString(KEY_VERSION, latest.version)
                putString(KEY_NOTES, latest.notes)
            }
            if (Versions.isNewer(latest.version, BuildConfig.VERSION_NAME)) {
                _available.value = latest
                Check.Available(latest)
            } else {
                _available.value = null
                Check.UpToDate
            }
        } catch (e: Exception) {
            Log.w("Updates", "controllo aggiornamenti fallito", e)
            Check.Failed
        }
    }

    /** Apre il download del nuovo APK nel browser; aperto il file, Android lo installa sopra l'attuale. */
    fun download(context: Context, version: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Releases.apkUrl(version).toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun prefs(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_VERSION = "latest_version"
    private const val KEY_NOTES = "latest_notes"
    private const val SIX_HOURS = 6 * 60 * 60 * 1000L
}
