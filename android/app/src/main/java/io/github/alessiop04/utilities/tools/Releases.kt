package io.github.alessiop04.utilities.tools

import io.github.alessiop04.utilities.BuildConfig
import io.github.alessiop04.utilities.util.Http
import org.json.JSONObject

/** Le release su GitHub: ognuna contiene l'APK utilities-X.Y.Z.apk. */
object Releases {
    data class Release(val version: String, val notes: String)

    fun latest(): Release {
        val json = JSONObject(Http.getText("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest", accept = "application/vnd.github+json"))
        return Release(json.getString("tag_name").removePrefix("v"), json.optString("body").orEmpty())
    }

    /** Link diretto all'APK: il browser lo scarica e Android propone di installarlo sopra la versione attuale. */
    fun apkUrl(version: String) = "https://github.com/${BuildConfig.REPO}/releases/download/v$version/utilities-$version.apk"

    val pageUrl get() = "https://github.com/${BuildConfig.REPO}"
}

object Versions {
    fun parse(v: String): List<Int> = v.trim().removePrefix("v").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    fun isNewer(candidate: String, current: String): Boolean {
        val a = parse(candidate)
        val b = parse(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }
}
