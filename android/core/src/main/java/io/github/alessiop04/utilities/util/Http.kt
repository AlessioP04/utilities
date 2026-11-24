package io.github.alessiop04.utilities.util

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Errore con un messaggio già pronto da mostrare all'utente. */
class FriendlyException(message: String, cause: Throwable? = null) : Exception(message, cause)

object Http {
    const val USER_AGENT = "utilities-android"

    fun open(url: String, timeoutMs: Int = 15_000): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }

    /** Testo della risposta, o eccezione se il codice non è 200. */
    fun getText(url: String, accept: String? = null): String {
        val conn = open(url)
        try {
            if (accept != null) conn.setRequestProperty("Accept", accept)
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code per $url")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** Messaggio comprensibile per gli errori di rete più comuni. */
    fun describe(e: Throwable): String = when (e) {
        is FriendlyException -> e.message.orEmpty()
        is java.net.UnknownHostException, is java.net.ConnectException -> "Nessuna connessione a internet."
        is java.net.SocketTimeoutException -> "La connessione è troppo lenta: riprova."
        is IOException -> "Problema di connessione: riprova."
        else -> "Errore inatteso (${e.javaClass.simpleName})."
    }
}
