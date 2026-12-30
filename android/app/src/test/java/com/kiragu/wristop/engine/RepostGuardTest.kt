package com.kiragu.wristop.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepostGuardTest {

    @Test
    fun samePostedAgainIsARepost() {
        val guard = RepostGuard()
        val stamp = RepostGuard.stamp(1_000L, "Call me", "Mum", "Call me")
        assertFalse(guard.isRepost("wa|mum", stamp))
        assertTrue(guard.isRepost("wa|mum", stamp))
        assertTrue(guard.isRepost("wa|mum", stamp))
    }

    @Test
    fun newMessageInSameChatIsNotARepost() {
        val guard = RepostGuard()
        assertFalse(guard.isRepost("wa|mum", RepostGuard.stamp(1_000L, "Call me", "Mum", "Call me")))
        assertFalse(guard.isRepost("wa|mum", RepostGuard.stamp(2_000L, "Call me", "Mum", "Call me")))
    }

    @Test
    fun sameWordsFromAnotherChatAreNotARepost() {
        val guard = RepostGuard()
        val stamp = RepostGuard.stamp(1_000L, "ok", "Mum", "ok")
        assertFalse(guard.isRepost("wa|mum", stamp))
        assertFalse(guard.isRepost("wa|dad", stamp))
    }

    @Test
    fun fallsBackToContentWhenNoTimestamp() {
        val guard = RepostGuard()
        val stamp = RepostGuard.stamp(null, null, "Mum", "Call me")
        assertFalse(guard.isRepost("sms|mum", stamp))
        assertTrue(guard.isRepost("sms|mum", stamp))
        assertFalse(guard.isRepost("sms|mum", RepostGuard.stamp(null, null, "Mum", "Now please")))
    }

    @Test
    fun seededNotificationCountsAsSeen() {
        val guard = RepostGuard()
        val stamp = RepostGuard.stamp(1_000L, "Call me", "Mum", "Call me")
        guard.seed("wa|mum", stamp)
        assertTrue(guard.isRepost("wa|mum", stamp))
    }

    @Test
    fun forgottenKeyAlertsAgain() {
        val guard = RepostGuard()
        val stamp = RepostGuard.stamp(null, null, "Mum", "ok")
        assertFalse(guard.isRepost("sms|mum", stamp))
        guard.forget("sms|mum")
        assertFalse(guard.isRepost("sms|mum", stamp))
    }
}
