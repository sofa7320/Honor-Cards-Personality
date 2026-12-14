package com.cardpersonality.honor.hook.xiaomi

import com.cardpersonality.honor.hook.CardIdentity
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Pure-JVM, thread-safe URL → positively observed card identities index (r3).
 *
 * Design constraints from real-device feedback and independent review:
 *  - Two or more installed cards may share the exact same default artwork URL. A single-valued
 *    URL→identity map either collapses them into one card or makes them overwrite each other, so
 *    each raw/normalized URL alias owns a LIST of identities.
 *  - Re-observing the same card refreshes its entry (e.g. a better display name) without creating
 *    duplicates; other cards are never overwritten.
 *  - A provisional URL-hash identity (`u_…`) created before a live CardInfo was available may be
 *    pruned when the SAME family's live id (`m_…`) is observed. Real `m_…` cards, even sharing the
 *    URL, are never pruned.
 */
internal class XiaomiArtworkIndex {

    private val byAlias = ConcurrentHashMap<String, CopyOnWriteArrayList<CardIdentity>>()

    /** Appends/refreshes [identity] under every alias key (raw URL + normalized URL). */
    fun add(keys: List<String>, identity: CardIdentity) {
        for (key in keys) {
            val list = byAlias.computeIfAbsent(key) { CopyOnWriteArrayList() }
            synchronized(list) {
                val existing = list.indexOfFirst { it.type == identity.type && it.id == identity.id }
                if (existing >= 0) list[existing] = identity else list.add(identity)
            }
        }
    }

    /** Distinct owners across all alias keys, preserving first-seen order. */
    fun owners(keys: List<String>): List<CardIdentity> {
        val out = LinkedHashMap<String, CardIdentity>()
        for (key in keys) {
            val list = byAlias[key] ?: continue
            for (identity in list) out[identity.type + "\u0000" + identity.id] = identity
        }
        return ArrayList(out.values)
    }

    /**
     * Removes provisional `u_…` entries of the same family as [real] from [keys] and returns what
     * was removed (so the engine can drop their provisional detected-card records). No-op unless
     * [real] carries a live `m_…` identity. Entries of other families and all `m_…` entries stay.
     */
    fun pruneProvisional(keys: List<String>, real: CardIdentity): List<CardIdentity> {
        if (!real.id.startsWith("m_")) return emptyList()
        val removed = LinkedHashMap<String, CardIdentity>()
        for (key in keys) {
            val list = byAlias[key] ?: continue
            synchronized(list) {
                val provisional = list.filter { it.type == real.type && it.id.startsWith("u_") }
                for (old in provisional) {
                    list.remove(old)
                    removed[old.type + "\u0000" + old.id] = old
                }
            }
        }
        return ArrayList(removed.values)
    }

    /** Number of alias slots that have ever been observed (diagnostics only). */
    fun aliasSlotCount(): Int = byAlias.size
}
