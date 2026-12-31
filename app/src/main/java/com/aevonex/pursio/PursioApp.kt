package com.aevonex.pursio

import android.app.Application
import com.aevonex.pursio.data.Prefs
import com.aevonex.pursio.data.Repository
import com.aevonex.pursio.data.Secrets

class PursioApp : Application() {
    lateinit var prefs: Prefs
    lateinit var secrets: Secrets
    val repo: Repository by lazy { Repository(this, prefs) }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        secrets = Secrets(this)
        com.aevonex.pursio.capture.Reminders.schedule(this)
        com.aevonex.pursio.capture.Reminders.scheduleNudge(this)
    }
}
