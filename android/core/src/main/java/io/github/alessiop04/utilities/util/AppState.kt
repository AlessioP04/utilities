package io.github.alessiop04.utilities.util

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Stato dell'app utile agli strumenti, senza che debbano conoscere le activity dell'app. */
object AppState {
    const val EXTRA_TOOL = "tool"
    const val EXTRA_LINK = "link"

    @Volatile
    private var started = 0

    /** C'è un'activity dell'app sullo schermo. */
    val isForeground get() = started > 0

    fun register(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                started++
            }

            override fun onActivityStopped(activity: Activity) {
                started--
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Intent che apre l'app (eventualmente su uno strumento, con un link da usare). */
    fun openIntent(context: Context, toolId: String? = null, link: String? = null): Intent =
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply {
                if (toolId != null) putExtra(EXTRA_TOOL, toolId)
                if (link != null) putExtra(EXTRA_LINK, link)
            }
}
