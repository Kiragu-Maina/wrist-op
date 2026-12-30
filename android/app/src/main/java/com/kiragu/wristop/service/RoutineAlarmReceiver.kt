package com.kiragu.wristop.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kiragu.wristop.WristOpApp
import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.EventSource
import com.kiragu.wristop.model.IncomingEvent

class RoutineAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val nudgeId = intent.getStringExtra(RoutineScheduler.EXTRA_NUDGE_ID) ?: return
        val title = intent.getStringExtra(RoutineScheduler.EXTRA_NUDGE_TITLE) ?: "Routine"
        val action = intent.getStringExtra(RoutineScheduler.EXTRA_NUDGE_ACTION) ?: "5-min check"

        val app = context.applicationContext as WristOpApp
        val store = app.store
        val nudge = store.getConfig().nudges.firstOrNull { it.id == nudgeId }

        if (nudge != null && nudge.enabled) {
            val event = IncomingEvent(
                source = EventSource.ROUTINE,
                sourceKey = "routine:$nudgeId",
                tag = "ROUTINE",
                title = title,
                body = action,
                tier = AlertTier.INTENTIONAL,
                isGroupChat = false
            )
            val result = store.evaluateAndRecord(event)
            if (result.allowed && result.card != null) {
                WristNotifier.post(context, result.card)
            }
            // Schedule tomorrow's occurrence
            RoutineScheduler.scheduleNext(context, nudge, forceTomorrow = true)
        }
    }
}
