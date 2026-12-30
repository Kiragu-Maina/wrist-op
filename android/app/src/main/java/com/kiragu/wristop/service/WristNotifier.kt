package com.kiragu.wristop.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kiragu.wristop.MainActivity
import com.kiragu.wristop.R
import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.PagerCard
import java.util.concurrent.atomic.AtomicInteger

/**
 * Emits the single curated 2-line pager notification under com.kiragu.wristop
 * so Mi Fitness mirrors ONLY what passed GatekeeperEngine to the watch.
 */
object WristNotifier {

    const val CHANNEL_ID = "wristop_alerts"
    private val nextNotificationId = AtomicInteger(1000)

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "WristOp Pager Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Curated high-signal alerts forwarded to your watch"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPostPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun post(context: Context, card: PagerCard) {
        if (!hasPostPermission(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (card.tier == AlertTier.CRITICAL) {
            NotificationCompat.PRIORITY_MAX
        } else {
            NotificationCompat.PRIORITY_HIGH
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wristop)
            .setContentTitle(card.formattedTitle())
            .setContentText(card.formattedBody())
            .setStyle(NotificationCompat.BigTextStyle().bigText(card.formattedBody()))
            .setPriority(priority)
            .setCategory(
                if (card.tier == AlertTier.CRITICAL) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_REMINDER
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // Unique ID ensures Mi Fitness treats each allowed event as a fresh buzz
        val id = nextNotificationId.incrementAndGet()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
