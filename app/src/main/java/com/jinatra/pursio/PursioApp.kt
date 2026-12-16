package com.jinatra.pursio

import android.app.Application
import com.jinatra.pursio.data.Prefs
import com.jinatra.pursio.data.Repository
import com.jinatra.pursio.data.Secrets

class PursioApp : Application() {
    lateinit var prefs: Prefs
    lateinit var secrets: Secrets
    val repo: Repository by lazy { Repository(this, prefs) }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        secrets = Secrets(this)
        com.jinatra.pursio.capture.Reminders.schedule(this)
    }
}
