package com.kiragu.wristop.engine

/**
 * Remembers the newest message already seen per notification key.
 *
 * Messaging apps re-post the same conversation notification (same key, same last message)
 * whenever anything else changes: another chat gets a message, a sync runs, the phone unlocks.
 * Without this guard each re-post looks like a new message once the dedupe cooldown has passed.
 */
class RepostGuard(private val maxEntries: Int = 200) {

    private val lastStampByKey = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > maxEntries
    }

    /** Returns true when this key already carried this exact message. Records the stamp either way. */
    @Synchronized
    fun isRepost(key: String, stamp: String): Boolean {
        val previous = lastStampByKey.put(key, stamp)
        return previous == stamp
    }

    /** Record without checking, for notifications that were already showing when the listener connected. */
    @Synchronized
    fun seed(key: String, stamp: String) {
        lastStampByKey[key] = stamp
    }

    @Synchronized
    fun forget(key: String) {
        lastStampByKey.remove(key)
    }

    companion object {
        /**
         * Identity of the newest message in a notification. The message timestamp is preferred,
         * so the same words sent again later still count as new.
         */
        fun stamp(lastMessageTimeMs: Long?, lastMessageText: String?, title: String, text: String): String =
            if (lastMessageTimeMs != null && lastMessageTimeMs > 0L) {
                "t:$lastMessageTimeMs:${lastMessageText.orEmpty().hashCode()}"
            } else {
                "c:${title.hashCode()}:${text.hashCode()}"
            }
    }
}
