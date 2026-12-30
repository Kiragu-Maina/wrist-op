package com.kiragu.wristop.engine

import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.AuditEntry
import com.kiragu.wristop.model.EvaluationResult
import com.kiragu.wristop.model.EventSource
import com.kiragu.wristop.model.GatekeeperConfig
import com.kiragu.wristop.model.GatekeeperState
import com.kiragu.wristop.model.GroupFilterRule
import com.kiragu.wristop.model.GroupPlatform
import com.kiragu.wristop.model.IncomingEvent
import com.kiragu.wristop.model.PagerCard
import com.kiragu.wristop.model.VipRule
import com.kiragu.wristop.model.WristMode

/**
 * Pure Kotlin rules engine (zero Android dependencies).
 * Enforces: default-deny, Focus/Normal/Sleep modes, 1-on-1 VIP contains match,
 * group-chat block, daily non-critical budget, per-source dedupe cooldown, and 2-line pager format.
 */
object GatekeeperEngine {

    private const val MAX_AUDIT_ENTRIES = 100
    private const val MIN_VIP_QUERY_LEN = 3

    // Matches wire titles from cli/wrist-ping: "[CRIT|OPS] Acme down" or "[INT|DEV] Build done"
    private val WIRE_TITLE_REGEX = Regex("""^\[(CRIT|INT)\|([A-Za-z0-9_-]{1,12})]\s*(.*)$""")

    data class ParsedNtfy(
        val tier: AlertTier,
        val tag: String,
        val cleanTitle: String
    )

    fun parseNtfyNotification(
        rawTitle: String,
        isHighPriority: Boolean
    ): ParsedNtfy {
        val trimmed = rawTitle.trim()
        val match = WIRE_TITLE_REGEX.find(trimmed)
        if (match != null) {
            val tierToken = match.groupValues[1]
            val tagToken = match.groupValues[2].uppercase()
            val rest = match.groupValues[3].trim().ifEmpty { "Alert" }
            val tier = if (tierToken == "CRIT") AlertTier.CRITICAL else AlertTier.INTENTIONAL
            return ParsedNtfy(tier = tier, tag = tagToken, cleanTitle = rest)
        }

        // Graceful fallback for plain ntfy curls without wrist-ping wire prefix
        val fallbackTier = if (isHighPriority) AlertTier.CRITICAL else AlertTier.INTENTIONAL
        val fallbackTag = if (isHighPriority) "OPS" else "NTFY"
        return ParsedNtfy(
            tier = fallbackTier,
            tag = fallbackTag,
            cleanTitle = trimmed.ifEmpty { "Alert" }
        )
    }

    /**
     * Case-insensitive contains match on 1-on-1 sender display name.
     * Enforces minimum 3 characters on the VIP query to prevent accidental broad matches.
     */
    fun matchVip(sender: String, vips: List<VipRule>): VipRule? {
        val normalizedSender = sender.trim().lowercase()
        if (normalizedSender.isEmpty()) return null

        return vips.firstOrNull { vip ->
            if (!vip.enabled) return@firstOrNull false
            val query = vip.name.trim().lowercase()
            query.length >= MIN_VIP_QUERY_LEN && normalizedSender.contains(query)
        }
    }

    /**
     * Matches a WhatsApp or Telegram group/channel notification against configured GroupFilterRules.
     * Step 1: Platform match (rule.platform == ANY or == eventPlatform) + group name contains (min 3 chars).
     * Step 2: If the rule defines keywords, at least one keyword must match (case-insensitive)
     *         in the notification title or body.
     */
    sealed class GroupMatchResult {
        data class Matched(val rule: GroupFilterRule) : GroupMatchResult()
        data class Excluded(val rule: GroupFilterRule, val matchedTerm: String) : GroupMatchResult()
        data class KeywordMiss(val rule: GroupFilterRule) : GroupMatchResult()
        data object NoGroupMatch : GroupMatchResult()
    }

    fun matchGroupFilter(
        platform: GroupPlatform?,
        groupTitle: String,
        searchableText: String,
        rules: List<GroupFilterRule>
    ): GroupMatchResult {
        val normalizedGroup = groupTitle.trim().lowercase()
        if (normalizedGroup.isEmpty()) return GroupMatchResult.NoGroupMatch

        val groupMatches = rules.filter { rule ->
            val q = rule.groupName.trim().lowercase()
            val platformMatches = rule.platform == GroupPlatform.ANY ||
                platform == null ||
                rule.platform == platform
            rule.enabled && platformMatches && q.length >= MIN_VIP_QUERY_LEN && normalizedGroup.contains(q)
        }
        if (groupMatches.isEmpty()) return GroupMatchResult.NoGroupMatch

        val normalizedText = searchableText.lowercase()
        var firstExclusion: GroupMatchResult.Excluded? = null

        for (rule in groupMatches) {
            val cleanExcludes = rule.excludeTerms.map { it.trim() }.filter { it.isNotEmpty() }
            val hitExclude = cleanExcludes.firstOrNull { normalizedText.contains(it.lowercase()) }
            if (hitExclude != null) {
                if (firstExclusion == null) {
                    firstExclusion = GroupMatchResult.Excluded(rule, hitExclude)
                }
                continue
            }

            val cleanKeywords = rule.keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            if (cleanKeywords.isEmpty() || cleanKeywords.any { normalizedText.contains(it) }) {
                return GroupMatchResult.Matched(rule)
            }
        }
        return firstExclusion ?: GroupMatchResult.KeywordMiss(groupMatches.first())
    }

    fun looksLikeGroupChat(title: String, isGroupConversationFlag: Boolean): Boolean {
        if (isGroupConversationFlag) return true
        val trimmed = title.trim()
        // WhatsApp formats group titles as "Group Name: Sender" or "Group Name (3 messages): Sender"
        return trimmed.contains(": ")
    }

    fun evaluate(
        event: IncomingEvent,
        config: GatekeeperConfig,
        state: GatekeeperState,
        nowMs: Long,
        todayKey: String
    ): EvaluationResult {
        // 1. Midnight day rollover + prune stale dedupe entries
        val rolledState = rollOverIfNeeded(state, todayKey, nowMs, config.dedupeWindowMinutes)

        // 2. Explicit test buzz bypasses mode/budget/dedupe so user can verify watch pairing anytime
        if (event.source == EventSource.TEST) {
            val card = PagerCard(
                tag = event.tag,
                title = event.title,
                body = event.body,
                tier = AlertTier.INTENTIONAL
            )
            val entry = AuditEntry(
                timestampMs = nowMs,
                source = event.source,
                tier = event.tier,
                title = card.formattedTitle(),
                allowed = true,
                reason = "Test buzz"
            )
            return EvaluationResult(
                allowed = true,
                card = card,
                reason = "Test buzz",
                newState = rolledState.copy(
                    auditLog = prependAudit(rolledState.auditLog, entry)
                )
            )
        }

        // 3. Group chats (WhatsApp or Telegram) are default-deny unless matching an enabled GroupFilterRule
        var effectiveEvent = event
        if (event.source == EventSource.GROUP_FILTER || (event.source == EventSource.PHONE_VIP && event.isGroupChat)) {
            when (val match = matchGroupFilter(event.platform, event.sender, "${event.title} ${event.body}", config.groupFilters)) {
                is GroupMatchResult.NoGroupMatch -> {
                    return block(rolledState, event, nowMs, "Group chat blocked")
                }
                is GroupMatchResult.Excluded -> {
                    return block(rolledState, event, nowMs, "Excluded (${match.matchedTerm})")
                }
                is GroupMatchResult.KeywordMiss -> {
                    return block(rolledState, event, nowMs, "Keyword miss (${match.rule.groupName})")
                }
                is GroupMatchResult.Matched -> {
                    val tag = event.platform?.tag ?: match.rule.platform.tag
                    effectiveEvent = event.copy(
                        source = EventSource.GROUP_FILTER,
                        sourceKey = "grp:${match.rule.id}",
                        tag = tag,
                        tier = match.rule.tier,
                        title = match.rule.groupName
                    )
                }
            }
        } else if (event.source == EventSource.PHONE_VIP) {
            // 4. 1-on-1 phone messages require an enabled VIP match (default-deny)
            val matchedVip = matchVip(event.sender, config.vips)
            if (matchedVip == null) {
                return block(rolledState, event, nowMs, "Not a VIP")
            }
        }

        // 5. Mode enforcement
        when (config.mode) {
            WristMode.SLEEP -> {
                return block(rolledState, effectiveEvent, nowMs, "Sleep mode")
            }
            WristMode.FOCUS -> {
                if (effectiveEvent.tier != AlertTier.CRITICAL) {
                    return block(rolledState, effectiveEvent, nowMs, "Focus mode (Critical only)")
                }
            }
            WristMode.NORMAL -> Unit
        }

        // 6. Strict daily budget for INTENTIONAL tier (CRITICAL bypasses budget)
        if (effectiveEvent.tier == AlertTier.INTENTIONAL && rolledState.intentionalUsedToday >= config.dailyBudget) {
            return block(
                rolledState,
                effectiveEvent,
                nowMs,
                "Daily budget reached (${rolledState.intentionalUsedToday}/${config.dailyBudget})"
            )
        }

        // 7. Per-source dedupe cooldown across BOTH tiers
        val cooldownMs = config.dedupeWindowMinutes.coerceAtLeast(0) * 60_000L
        val lastAllowedMs = rolledState.dedupeMap[effectiveEvent.sourceKey]
        if (cooldownMs > 0 && lastAllowedMs != null && (nowMs - lastAllowedMs) < cooldownMs) {
            return block(rolledState, effectiveEvent, nowMs, "Deduped (${config.dedupeWindowMinutes}m cooldown)")
        }

        // 8. Allow -> format 2-line pager card, update counters & dedupe map
        val card = PagerCard(
            tag = effectiveEvent.tag,
            title = effectiveEvent.title,
            body = effectiveEvent.body,
            tier = effectiveEvent.tier
        )
        val nextUsed = if (effectiveEvent.tier == AlertTier.INTENTIONAL) {
            rolledState.intentionalUsedToday + 1
        } else {
            rolledState.intentionalUsedToday
        }
        val nextDedupe = rolledState.dedupeMap.toMutableMap().apply {
            put(effectiveEvent.sourceKey, nowMs)
        }
        val reason = if (effectiveEvent.tier == AlertTier.CRITICAL) "Critical allowed" else "Budget $nextUsed/${config.dailyBudget}"
        val entry = AuditEntry(
            timestampMs = nowMs,
            source = effectiveEvent.source,
            tier = effectiveEvent.tier,
            title = card.formattedTitle(),
            allowed = true,
            reason = reason
        )

        return EvaluationResult(
            allowed = true,
            card = card,
            reason = reason,
            newState = rolledState.copy(
                intentionalUsedToday = nextUsed,
                dedupeMap = nextDedupe,
                auditLog = prependAudit(rolledState.auditLog, entry)
            )
        )
    }

    private fun rollOverIfNeeded(
        state: GatekeeperState,
        todayKey: String,
        nowMs: Long,
        dedupeWindowMinutes: Int
    ): GatekeeperState {
        val retentionMs = maxOf(dedupeWindowMinutes, 60) * 60_000L
        val prunedDedupe = state.dedupeMap.filterValues { ts -> (nowMs - ts) < retentionMs }

        return if (state.dayKey != todayKey) {
            state.copy(
                dayKey = todayKey,
                intentionalUsedToday = 0,
                blockedToday = 0,
                dedupeMap = prunedDedupe
            )
        } else {
            state.copy(dedupeMap = prunedDedupe)
        }
    }

    private fun block(
        state: GatekeeperState,
        event: IncomingEvent,
        nowMs: Long,
        reason: String
    ): EvaluationResult {
        val entry = AuditEntry(
            timestampMs = nowMs,
            source = event.source,
            tier = event.tier,
            title = event.title.take(40),
            allowed = false,
            reason = reason
        )
        return EvaluationResult(
            allowed = false,
            card = null,
            reason = reason,
            newState = state.copy(
                blockedToday = state.blockedToday + 1,
                auditLog = prependAudit(state.auditLog, entry)
            )
        )
    }

    private fun prependAudit(existing: List<AuditEntry>, entry: AuditEntry): List<AuditEntry> {
        val next = ArrayList<AuditEntry>(minOf(existing.size + 1, MAX_AUDIT_ENTRIES))
        next.add(entry)
        val takeCount = minOf(existing.size, MAX_AUDIT_ENTRIES - 1)
        for (i in 0 until takeCount) {
            next.add(existing[i])
        }
        return next
    }
}
