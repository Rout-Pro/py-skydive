package com.gyanrout.p.skydive

import android.app.Application
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.island.OriginIslandController

class PApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PPreferences.init(this)
        PyChime.init(this)
        OriginIslandController.ensureNotificationChannel(this)
    }
}
