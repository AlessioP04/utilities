package io.github.alessiop04.utilities.tools

import android.content.Context
import androidx.core.content.edit
import io.github.alessiop04.utilities.ocr.OcrTool
import io.github.alessiop04.utilities.youtube.YoutubeTool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Gli strumenti dell'app e quali l'utente tiene nella home. Gli strumenti nascosti non pesano: il loro
 * codice non viene nemmeno caricato. Quelli arrivati con un aggiornamento restano nel catalogo, segnati come
 * novità, finché l'utente non decide di aggiungerli.
 */
object Tools {
    private val factories: Map<String, () -> Tool> = mapOf(
        "youtube" to ::YoutubeTool,
        "ocr" to ::OcrTool,
    )
    private val instances = HashMap<String, Tool>()

    private val _enabled = MutableStateFlow<Set<String>>(emptySet())
    val enabled: StateFlow<Set<String>> = _enabled

    /** Strumenti che l'utente non ha ancora visto (arrivati con un aggiornamento). */
    private val _new = MutableStateFlow<Set<String>>(emptySet())
    val new: StateFlow<Set<String>> = _new

    fun init(context: Context) {
        val prefs = prefs(context)
        val all = Catalog.tools.map { it.id }.toSet()
        val enabled = prefs.getStringSet(KEY_ENABLED, null)
        if (enabled == null) {
            // Primo avvio: tutti gli strumenti esistenti, poi l'utente toglie quelli che non gli servono
            prefs.edit { putStringSet(KEY_ENABLED, all); putStringSet(KEY_KNOWN, all) }
            _enabled.value = all
        } else {
            val known = prefs.getStringSet(KEY_KNOWN, emptySet()).orEmpty()
            _enabled.value = enabled intersect all
            _new.value = all - known
        }
    }

    fun tool(id: String): Tool? = synchronized(instances) {
        instances[id] ?: factories[id]?.invoke()?.also { instances[id] = it }
    }

    fun isEnabled(id: String) = id in _enabled.value

    fun setEnabled(context: Context, id: String, on: Boolean) {
        _enabled.value = if (on) _enabled.value + id else _enabled.value - id
        _new.value = _new.value - id
        prefs(context).edit {
            putStringSet(KEY_ENABLED, _enabled.value)
            putStringSet(KEY_KNOWN, prefs(context).getStringSet(KEY_KNOWN, emptySet()).orEmpty() + id)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("tools", Context.MODE_PRIVATE)

    private const val KEY_ENABLED = "enabled"
    private const val KEY_KNOWN = "known"
}
