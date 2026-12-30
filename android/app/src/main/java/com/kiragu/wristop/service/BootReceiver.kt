package com.kiragu.wristop.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kiragu.wristop.WristOpApp

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as WristOpApp
        RoutineScheduler.syncAll(context, app.store.getConfig().nudges)
    }
}
