package io.github.dragjon.eigentone

import android.app.Application
import io.github.dragjon.eigentone.data.CrashLog
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.engine.MonoSwitch

class EigentoneApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        Repo.init(this)
        // Started with the app rather than the service, so Mono audio is handed back even after the service stops.
        MonoSwitch.start(this)
    }
}
