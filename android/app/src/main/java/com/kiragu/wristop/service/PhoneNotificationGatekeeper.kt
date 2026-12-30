package com.kiragu.wristop.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kiragu.wristop.WristOpApp
import androidx.core.app.NotificationCompat
import com.kiragu.wristop.engine.GatekeeperEngine
import com.kiragu.wristop.engine.RepostGuard
import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.EventSource
import com.kiragu.wristop.model.GroupPlatform
import com.kiragu.wristop.model.IncomingEvent

/**
 * Single gatekeeper for:
 *  1) Official ntfy Android app (io.heckel.ntfy) -> VPS prod alerts & Mac agent callbacks
 *  2) Allowed 1-on-1 messaging apps (WhatsApp, WhatsApp Business, Google Messages) -> VIP humans only
 *  3) Everything else -> silently counted as blocked noise, never reaches Mi Fitness / watch.
 */
class PhoneNotificationGatekeeper : NotificationListenerService() {

    private val repostGuard = RepostGuard()

    override fun onListenerConnected() {
        // Chats already showing must not buzz when the app next re-posts them
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        for (sbn in active) {
            if (!isChatPackage(sbn.packageName)) continue
            val n = sbn.notification ?: continue
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            repostGuard.seed(sbn.key, messageStamp(n))
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null && isChatPackage(sbn.packageName)) repostGuard.forget(sbn.key)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // Line-1 self-loop guard: never re-evaluate WristOp's own notifications
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (sbn.packageName in IGNORED_SYSTEM_PACKAGES) return

        val store = (application as WristOpApp).store
        val extras = notification.extras

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawText = (
            extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            )?.toString()?.trim().orEmpty()

        if (rawTitle.isEmpty() && rawText.isEmpty()) return

        // WhatsApp/Telegram/SMS re-post the same unread message many times; only the first one counts
        if (isChatPackage(sbn.packageName) && repostGuard.isRepost(sbn.key, messageStamp(notification))) return

        when (sbn.packageName) {
            NTFY_PACKAGE -> handleNtfy(sbn, rawTitle, rawText, notification)
            in TELEGRAM_PACKAGES -> handleTelegram(rawTitle, rawText, extras)
            in MESSAGING_PACKAGES -> handleMessaging(sbn, rawTitle, rawText, extras)
            else -> store.recordSilentNonWatchNoise()
        }
    }

    private fun handleNtfy(
        sbn: StatusBarNotification,
        rawTitle: String,
        rawText: String,
        notification: Notification
    ) {
        val store = (application as WristOpApp).store
        val channelId = notification.channelId?.lowercase().orEmpty()
        val isHighPriority = channelId.contains("max") || channelId.contains("high")

        val parsed = GatekeeperEngine.parseNtfyNotification(
            rawTitle = rawTitle,
            isHighPriority = isHighPriority
        )

        val event = IncomingEvent(
            source = EventSource.NTFY,
            sourceKey = "ntfy:${parsed.cleanTitle.lowercase()}",
            tag = parsed.tag,
            title = parsed.cleanTitle,
            body = rawText.ifEmpty { parsed.cleanTitle },
            tier = parsed.tier,
            isGroupChat = false
        )

        val result = store.evaluateAndRecord(event)
        if (result.allowed && result.card != null) {
            WristNotifier.post(this, result.card)
        }

        // Prevent duplicate lock-screen notification on Pixel when WristOp has handled it
        if (store.getConfig().autoDismissNtfy) {
            runCatching { cancelNotification(sbn.key) }
        }
    }

    private fun handleTelegram(
        rawTitle: String,
        rawText: String,
        extras: android.os.Bundle
    ) {
        val store = (application as WristOpApp).store
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.toString()?.trim().orEmpty()
        val groupCandidate = conversationTitle.ifEmpty { rawTitle }
        val body = rawText.ifEmpty { rawTitle }

        val event = IncomingEvent(
            source = EventSource.GROUP_FILTER,
            sourceKey = "tg:${groupCandidate.lowercase()}",
            tag = "TG",
            sender = groupCandidate,
            title = rawTitle.ifEmpty { groupCandidate },
            body = body,
            tier = AlertTier.INTENTIONAL,
            isGroupChat = true,
            platform = GroupPlatform.TELEGRAM
        )

        val result = store.evaluateAndRecord(event)
        if (result.allowed && result.card != null) {
            WristNotifier.post(this, result.card)
        }
    }

    private fun handleMessaging(
        sbn: StatusBarNotification,
        rawTitle: String,
        rawText: String,
        extras: android.os.Bundle
    ) {
        val store = (application as WristOpApp).store
        val isGroupFlag = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        val isGroup = GatekeeperEngine.looksLikeGroupChat(rawTitle, isGroupFlag)
        val isWhatsApp = sbn.packageName == "com.whatsapp" || sbn.packageName == "com.whatsapp.w4b"
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.toString()?.trim().orEmpty()
        val senderOrGroup = if (isGroup && conversationTitle.isNotEmpty()) conversationTitle else rawTitle

        val event = IncomingEvent(
            source = EventSource.PHONE_VIP,
            sourceKey = "phone:${sbn.packageName}:${senderOrGroup.lowercase()}",
            tag = if (isGroup && isWhatsApp) "WA" else "VIP",
            sender = senderOrGroup,
            title = rawTitle,
            body = rawText.ifEmpty { "New message" },
            tier = AlertTier.CRITICAL,
            isGroupChat = isGroup,
            platform = if (isWhatsApp) GroupPlatform.WHATSAPP else null
        )

        val result = store.evaluateAndRecord(event)
        if (result.allowed && result.card != null) {
            WristNotifier.post(this, result.card)
        }
    }

    private fun isChatPackage(pkg: String): Boolean =
        pkg in MESSAGING_PACKAGES || pkg in TELEGRAM_PACKAGES

    private fun messageStamp(notification: Notification): String {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (
            extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            )?.toString()?.trim().orEmpty()
        val last = runCatching {
            NotificationCompat.MessagingStyle
                .extractMessagingStyleFromNotification(notification)
                ?.messages
                ?.lastOrNull()
        }.getOrNull()
        return RepostGuard.stamp(last?.timestamp, last?.text?.toString(), title, text)
    }

    companion object {
        const val NTFY_PACKAGE = "io.heckel.ntfy"

        val TELEGRAM_PACKAGES = setOf(
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.thunderdog.challegram"
        )

        val MESSAGING_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.google.android.apps.messaging"
        )

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.vending",
            "com.google.android.gms"
        )
    }
}
