package io.github.alessiop04.utilities

import android.app.Application
import io.github.alessiop04.utilities.tools.Tools
import io.github.alessiop04.utilities.tools.Updates
import io.github.alessiop04.utilities.util.AppState

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppState.register(this)
        Tools.init(this)
        Updates.restore(this)
    }
}
