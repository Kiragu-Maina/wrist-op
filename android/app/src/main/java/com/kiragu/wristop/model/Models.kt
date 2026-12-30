package com.kiragu.wristop.model

enum class WristMode(val label: String, val subtitle: String) {
    FOCUS("FOCUS", "Critical only (VIPs + prod ops)"),
    NORMAL("NORMAL", "Critical + Intentional (budgeted)"),
    SLEEP("SLEEP", "All wrist buzzes silenced")
}

enum class AlertTier {
    CRITICAL,
    INTENTIONAL
}

enum class EventSource {
    PHONE_VIP,
    GROUP_FILTER,
    NTFY,
    ROUTINE,
    TEST
}

enum class GroupPlatform(val label: String, val tag: String) {
    WHATSAPP("WhatsApp", "WA"),
    TELEGRAM("Telegram", "TG"),
    ANY("Both", "GRP")
}

data class VipRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true
)

data class GroupFilterRule(
    val id: String,
    val platform: GroupPlatform = GroupPlatform.TELEGRAM,
    val groupName: String,
    val keywords: List<String> = emptyList(),
    val excludeTerms: List<String> = emptyList(),
    val tier: AlertTier = AlertTier.INTENTIONAL,
    val enabled: Boolean = true
)

data class RoutineNudge(
    val id: String,
    val hour: Int,
    val minute: Int,
    val title: String,
    val action: String,
    val enabled: Boolean = true
)

data class IncomingEvent(
    val source: EventSource,
    val sourceKey: String,
    val tag: String,
    val sender: String = "",
    val title: String,
    val body: String,
    val tier: AlertTier,
    val isGroupChat: Boolean = false,
    val platform: GroupPlatform? = null
)

data class PagerCard(
    val tag: String,
    val title: String,
    val body: String,
    val tier: AlertTier
) {
    fun formattedTitle(): String {
        val cleanTag = tag.trim().uppercase().ifEmpty { "ALERT" }
        val cleanTitle = title.replace("\n", " ").trim().take(36)
        return "[$cleanTag] $cleanTitle"
    }

    fun formattedBody(): String =
        body.replace("\n", " ").replace(Regex("\\s+"), " ").trim().take(80)
}

data class AuditEntry(
    val timestampMs: Long,
    val source: EventSource,
    val tier: AlertTier,
    val title: String,
    val allowed: Boolean,
    val reason: String
)

data class GatekeeperConfig(
    val mode: WristMode = WristMode.NORMAL,
    val dailyBudget: Int = 6,
    val dedupeWindowMinutes: Int = 5,
    val autoDismissNtfy: Boolean = true,
    val vips: List<VipRule> = emptyList(),
    val groupFilters: List<GroupFilterRule> = emptyList(),
    val nudges: List<RoutineNudge> = defaultNudges()
) {
    companion object {
        fun defaultNudges(): List<RoutineNudge> = listOf(
            RoutineNudge(
                id = "x-morning-post",
                hour = 10,
                minute = 30,
                title = "10:30 X Post",
                action = "Pick 1 draft, tweak 2 lines, hit send (5m)",
                enabled = true
            ),
            RoutineNudge(
                id = "x-afternoon-replies",
                hour = 16,
                minute = 30,
                title = "4:30 X Replies",
                action = "Stand up. Reply to 3 posts in your niche (5m)",
                enabled = true
            )
        )
    }
}

data class GatekeeperState(
    val dayKey: String = "",
    val intentionalUsedToday: Int = 0,
    val blockedToday: Int = 0,
    val dedupeMap: Map<String, Long> = emptyMap(),
    val auditLog: List<AuditEntry> = emptyList()
)

data class EvaluationResult(
    val allowed: Boolean,
    val card: PagerCard?,
    val reason: String,
    val newState: GatekeeperState
)

data class UiSnapshot(
    val config: GatekeeperConfig,
    val state: GatekeeperState
)
