package com.kiragu.wristop.engine

import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.EventSource
import com.kiragu.wristop.model.GatekeeperConfig
import com.kiragu.wristop.model.GatekeeperState
import com.kiragu.wristop.model.GroupFilterRule
import com.kiragu.wristop.model.GroupPlatform
import com.kiragu.wristop.model.IncomingEvent
import com.kiragu.wristop.model.VipRule
import com.kiragu.wristop.model.WristMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GatekeeperEngineTest {

    private val baseTime = 1_700_000_000_000L
    private val today = "2026-12-27"
    private val tomorrow = "2026-12-28"

    @Test
    fun parseNtfyWirePrefix_criticalAndIntentional() {
        val crit = GatekeeperEngine.parseNtfyNotification("[CRIT|RADIUS] Acme down", isHighPriority = false)
        assertEquals(AlertTier.CRITICAL, crit.tier)
        assertEquals("RADIUS", crit.tag)
        assertEquals("Acme down", crit.cleanTitle)

        val dev = GatekeeperEngine.parseNtfyNotification("[INT|DEV] Build done", isHighPriority = false)
        assertEquals(AlertTier.INTENTIONAL, dev.tier)
        assertEquals("DEV", dev.tag)
        assertEquals("Build done", dev.cleanTitle)
    }

    @Test
    fun defaultDeny_blocksNonVipAndGroupChats() {
        val config = GatekeeperConfig(
            vips = listOf(VipRule("1", "Mom", enabled = true))
        )
        val state = GatekeeperState(dayKey = today)

        val stranger = IncomingEvent(
            source = EventSource.PHONE_VIP,
            sourceKey = "phone:wa:stranger",
            tag = "VIP",
            sender = "Random Guy",
            title = "Random Guy",
            body = "Hey",
            tier = AlertTier.CRITICAL
        )
        val r1 = GatekeeperEngine.evaluate(stranger, config, state, baseTime, today)
        assertFalse(r1.allowed)
        assertEquals("Not a VIP", r1.reason)
        assertEquals(1, r1.newState.blockedToday)

        val groupChat = IncomingEvent(
            source = EventSource.PHONE_VIP,
            sourceKey = "phone:wa:family:mom",
            tag = "VIP",
            sender = "Family Group: Mom ❤️",
            title = "Family Group: Mom ❤️",
            body = "Dinner at 7",
            tier = AlertTier.CRITICAL,
            isGroupChat = true
        )
        val r2 = GatekeeperEngine.evaluate(groupChat, config, r1.newState, baseTime + 1_000, today)
        assertFalse(r2.allowed)
        assertEquals("Group chat blocked", r2.reason)
        assertEquals(2, r2.newState.blockedToday)
    }

    @Test
    fun vipContainsMatch_allowsOneOnOneAndDedupesBurst() {
        val config = GatekeeperConfig(
            mode = WristMode.FOCUS,
            dedupeWindowMinutes = 5,
            vips = listOf(VipRule("1", "mom", enabled = true))
        )
        val state = GatekeeperState(dayKey = today)

        val dm = IncomingEvent(
            source = EventSource.PHONE_VIP,
            sourceKey = "phone:wa:mom ❤️",
            tag = "VIP",
            sender = "Mom ❤️",
            title = "Mom ❤️",
            body = "Call me when free",
            tier = AlertTier.CRITICAL
        )

        val r1 = GatekeeperEngine.evaluate(dm, config, state, baseTime, today)
        assertTrue(r1.allowed)
        assertNotNull(r1.card)
        assertEquals("[VIP] Mom ❤️", r1.card!!.formattedTitle())

        // Second message 60 seconds later is deduped
        val r2 = GatekeeperEngine.evaluate(dm, config, r1.newState, baseTime + 60_000L, today)
        assertFalse(r2.allowed)
        assertTrue(r2.reason.contains("Deduped"))

        // Message after 5 minutes is allowed again
        val r3 = GatekeeperEngine.evaluate(dm, config, r2.newState, baseTime + 5 * 60_000L, today)
        assertTrue(r3.allowed)
    }

    @Test
    fun focusAndSleepModes_enforceStrictLanes() {
        val focusCfg = GatekeeperConfig(mode = WristMode.FOCUS)
        val sleepCfg = GatekeeperConfig(mode = WristMode.SLEEP)
        val state = GatekeeperState(dayKey = today)

        val routine = IncomingEvent(
            source = EventSource.ROUTINE,
            sourceKey = "routine:x-post",
            tag = "ROUTINE",
            title = "10:30 X Post",
            body = "Pick 1 draft",
            tier = AlertTier.INTENTIONAL
        )
        val prod = IncomingEvent(
            source = EventSource.NTFY,
            sourceKey = "ntfy:radius",
            tag = "OPS",
            title = "Acme RADIUS down",
            body = "Check server logs",
            tier = AlertTier.CRITICAL
        )

        assertFalse(GatekeeperEngine.evaluate(routine, focusCfg, state, baseTime, today).allowed)
        assertTrue(GatekeeperEngine.evaluate(prod, focusCfg, state, baseTime, today).allowed)
        assertFalse(GatekeeperEngine.evaluate(prod, sleepCfg, state, baseTime, today).allowed)
    }

    @Test
    fun strictDailyBudget_capsIntentionalAndResetsAtMidnight() {
        val config = GatekeeperConfig(mode = WristMode.NORMAL, dailyBudget = 2, dedupeWindowMinutes = 0)
        var state = GatekeeperState(dayKey = today)

        fun devEvent(i: Int) = IncomingEvent(
            source = EventSource.NTFY,
            sourceKey = "ntfy:dev-$i",
            tag = "DEV",
            title = "Task $i",
            body = "Done",
            tier = AlertTier.INTENTIONAL
        )

        val r1 = GatekeeperEngine.evaluate(devEvent(1), config, state, baseTime, today)
        assertTrue(r1.allowed)
        state = r1.newState

        val r2 = GatekeeperEngine.evaluate(devEvent(2), config, state, baseTime + 1000, today)
        assertTrue(r2.allowed)
        state = r2.newState

        // 3rd intentional event exceeds 2/day budget
        val r3 = GatekeeperEngine.evaluate(devEvent(3), config, state, baseTime + 2000, today)
        assertFalse(r3.allowed)
        assertTrue(r3.reason.contains("Daily budget reached"))
        state = r3.newState

        // Critical prod alert STILL bypasses daily budget
        val prod = IncomingEvent(
            source = EventSource.NTFY,
            sourceKey = "ntfy:ops-1",
            tag = "OPS",
            title = "MikroTik offline",
            body = "Check node",
            tier = AlertTier.CRITICAL
        )
        val rProd = GatekeeperEngine.evaluate(prod, config, state, baseTime + 3000, today)
        assertTrue(rProd.allowed)
        state = rProd.newState

        // Next day resets budget
        val rNextDay = GatekeeperEngine.evaluate(devEvent(4), config, state, baseTime + 86_400_000L, tomorrow)
        assertTrue(rNextDay.allowed)
        assertEquals(1, rNextDay.newState.intentionalUsedToday)
        assertEquals(0, rNextDay.newState.blockedToday)
    }

    @Test
    fun vipMinimumLength_preventsOverbroadMatches() {
        val shortVip = listOf(VipRule("1", "Jo", enabled = true))
        assertNull(GatekeeperEngine.matchVip("John Doe", shortVip))
    }

    @Test
    fun groupFilterRule_filtersWhatsAppAndTelegramWithOptionalKeywords() {
        val tgRule = GroupFilterRule(
            id = "tg-1",
            platform = GroupPlatform.TELEGRAM,
            groupName = "Sales Reports",
            keywords = listOf("New Sale"),
            tier = AlertTier.CRITICAL,
            enabled = true
        )
        val waRule = GroupFilterRule(
            id = "wa-1",
            platform = GroupPlatform.WHATSAPP,
            groupName = "Acme Ops",
            keywords = listOf("down", "radius"),
            tier = AlertTier.CRITICAL,
            enabled = true
        )
        val config = GatekeeperConfig(
            mode = WristMode.FOCUS,
            dedupeWindowMinutes = 5,
            groupFilters = listOf(tgRule, waRule)
        )
        val state = GatekeeperState(dayKey = today)

        // 1. Unlisted Telegram group -> blocked
        val otherGroup = IncomingEvent(
            source = EventSource.GROUP_FILTER,
            sourceKey = "tg:memes",
            tag = "TG",
            sender = "Random Memes",
            title = "Random Memes",
            body = "New Sale lol",
            tier = AlertTier.INTENTIONAL,
            isGroupChat = true,
            platform = GroupPlatform.TELEGRAM
        )
        val rOther = GatekeeperEngine.evaluate(otherGroup, config, state, baseTime, today)
        assertFalse(rOther.allowed)
        assertEquals("Group chat blocked", rOther.reason)

        // 2. Listed Telegram group, keyword miss -> blocked
        val summary = IncomingEvent(
            source = EventSource.GROUP_FILTER,
            sourceKey = "tg:sales",
            tag = "TG",
            sender = "Sales Reports",
            title = "Sales Reports",
            body = "Daily signup count: 14",
            tier = AlertTier.INTENTIONAL,
            isGroupChat = true,
            platform = GroupPlatform.TELEGRAM
        )
        val rMiss = GatekeeperEngine.evaluate(summary, config, rOther.newState, baseTime + 1_000, today)
        assertFalse(rMiss.allowed)
        assertTrue(rMiss.reason.contains("Keyword miss"))

        // 3. Listed Telegram group, keyword hit + CRITICAL -> allowed even in FOCUS mode!
        val sale = IncomingEvent(
            source = EventSource.GROUP_FILTER,
            sourceKey = "tg:sales",
            tag = "TG",
            sender = "Sales Reports",
            title = "Sales Reports",
            body = "New Sale: $29 Pro Plan",
            tier = AlertTier.INTENTIONAL,
            isGroupChat = true,
            platform = GroupPlatform.TELEGRAM
        )
        val rHit = GatekeeperEngine.evaluate(sale, config, rMiss.newState, baseTime + 2_000, today)
        assertTrue(rHit.allowed)
        assertEquals("[TG] Sales Reports", rHit.card!!.formattedTitle())

        // 4. WhatsApp group matching rule + keyword -> allowed with [WA] tag!
        val waOutage = IncomingEvent(
            source = EventSource.PHONE_VIP,
            sourceKey = "phone:wa:acme ops",
            tag = "WA",
            sender = "Acme Ops",
            title = "Acme Ops: Alex",
            body = "Acme RADIUS is down",
            tier = AlertTier.CRITICAL,
            isGroupChat = true,
            platform = GroupPlatform.WHATSAPP
        )
        val rWaHit = GatekeeperEngine.evaluate(waOutage, config, rHit.newState, baseTime + 3_000, today)
        assertTrue(rWaHit.allowed)
        assertEquals("[WA] Acme Ops", rWaHit.card!!.formattedTitle())

        // 5. Platform isolation: Telegram rule must NOT match a WhatsApp group of the same name
        val waSpoof = waOutage.copy(sender = "Sales Reports", title = "Sales Reports: Bot", body = "New Sale")
        val rWrongPlatform = GatekeeperEngine.evaluate(waSpoof, config, rWaHit.newState, baseTime + 4_000, today)
        assertFalse(rWrongPlatform.allowed)
        assertEquals("Group chat blocked", rWrongPlatform.reason)

        // 6. Exclude people / words vetoes even when include keyword matches!
        val waWithExclude = waRule.copy(excludeTerms = listOf("ChatterBot", "test"))
        val excludeCfg = config.copy(groupFilters = listOf(tgRule, waWithExclude))
        val excludedSenderMsg = IncomingEvent(
            source = EventSource.PHONE_VIP,
            sourceKey = "phone:wa:acme ops",
            tag = "WA",
            sender = "Acme Ops",
            title = "Acme Ops: ChatterBot",
            body = "Acme RADIUS is down",
            tier = AlertTier.CRITICAL,
            isGroupChat = true,
            platform = GroupPlatform.WHATSAPP
        )
        val rExcluded = GatekeeperEngine.evaluate(excludedSenderMsg, excludeCfg, rWrongPlatform.newState, baseTime + 5_000, today)
        assertFalse(rExcluded.allowed)
        assertEquals("Excluded (ChatterBot)", rExcluded.reason)
    }
}
