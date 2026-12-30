package com.kiragu.wristop.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kiragu.wristop.model.RoutineNudge
import java.util.Calendar

/**
 * Schedules on-device routine nudges using AlarmManager.setAndAllowWhileIdle
 * (zero SCHEDULE_EXACT_ALARM crash risk on Android 14/15; works when Mac is asleep).
 */
object RoutineScheduler {

    const val EXTRA_NUDGE_ID = "nudge_id"
    const val EXTRA_NUDGE_TITLE = "nudge_title"
    const val EXTRA_NUDGE_ACTION = "nudge_action"

    fun syncAll(context: Context, nudges: List<RoutineNudge>) {
        nudges.forEach { nudge ->
            if (nudge.enabled) {
                scheduleNext(context, nudge, forceTomorrow = false)
            } else {
                cancel(context, nudge.id)
            }
        }
    }

    fun scheduleNext(context: Context, nudge: RoutineNudge, forceTomorrow: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMillis = nextTriggerMillis(nudge.hour, nudge.minute, forceTomorrow)
        val pendingIntent = buildPendingIntent(context, nudge)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    fun cancel(context: Context, nudgeId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RoutineAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            nudgeId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, nudge: RoutineNudge): PendingIntent {
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            putExtra(EXTRA_NUDGE_ID, nudge.id)
            putExtra(EXTRA_NUDGE_TITLE, nudge.title)
            putExtra(EXTRA_NUDGE_ACTION, nudge.action)
        }
        return PendingIntent.getBroadcast(
            context,
            nudge.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun nextTriggerMillis(hour: Int, minute: Int, forceTomorrow: Boolean): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (forceTomorrow || !target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }
}
