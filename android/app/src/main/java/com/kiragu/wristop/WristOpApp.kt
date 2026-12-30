package com.kiragu.wristop

import android.app.Application
import com.kiragu.wristop.data.WristOpStore
import com.kiragu.wristop.service.RoutineScheduler
import com.kiragu.wristop.service.WristNotifier

class WristOpApp : Application() {

    lateinit var store: WristOpStore
        private set

    override fun onCreate() {
        super.onCreate()
        store = WristOpStore(this)
        WristNotifier.ensureChannel(this)
        RoutineScheduler.syncAll(this, store.getConfig().nudges)
    }
}
