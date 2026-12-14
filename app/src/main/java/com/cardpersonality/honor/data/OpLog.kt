package com.cardpersonality.honor.data

import android.content.Context
import android.util.Log
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Diagnostics journal: a thread-safe in-memory ring of the last [MAX_ENTRIES] operations persisted
 * asynchronously to `files/oplog.txt` as `时间|来源|操作|详情` lines.
 *
 * Architecture optimization (v0.2.32):
 *  - Uses immutable [DateTimeFormatter] instead of unsynchronized [java.text.SimpleDateFormat].
 *  - Keeps an in-memory [ArrayDeque] ring buffer lazily hydrated from disk once per target file,
 *    eliminating O(N) disk reads + atomic rewrites on every [record] call.
 *  - Coalesces disk writes via a single daemon writer thread (150 ms debounce) while [read]/[report]
 *    always serve the live in-memory ring immediately.
 */
object OpLog {
    const val FILE_NAME = "oplog.txt"
    const val MAX_ENTRIES = 300

    private const val TAG = "CardPersonality"
    private const val MAX_DETAIL = 400
    private const val FLUSH_DEBOUNCE_MS = 150L

    private val lock = Any()
    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

    private val writerExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "cardpersonality-oplog-writer").apply { isDaemon = true }
    }

    private var loadedFile: File? = null
    private val ring = ArrayDeque<String>(MAX_ENTRIES + 8)
    private var dirty = false
    private var pendingFlush: ScheduledFuture<*>? = null

    fun file(ctx: Context): File = File(ctx.filesDir, FILE_NAME)

    /** Appends one journal entry (keeps at most [MAX_ENTRIES] lines). Non-blocking; never throws. */
    fun record(ctx: Context?, source: String, action: String, detail: String = "") {
        val context = ctx ?: return
        recordToFile(file(context), source, action, detail)
    }

    internal fun recordToFile(
        target: File,
        source: String,
        action: String,
        detail: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val line = buildLine(source, action, detail, nowMs)
        synchronized(lock) {
            try {
                ensureHydratedLocked(target)
                ring.addLast(line)
                while (ring.size > MAX_ENTRIES) {
                    ring.removeFirst()
                }
                dirty = true
                scheduleFlushLocked(target)
            } catch (t: Throwable) {
                runCatching { Log.w(TAG, "oplog record failed", t) }
            }
        }
    }

    /** Flushes any pending in-memory journal entries to disk synchronously. */
    fun flushSync(ctx: Context) {
        flushFileSync(file(ctx))
    }

    internal fun flushFileSync(target: File) {
        val snapshot: List<String> = synchronized(lock) {
            if (loadedFile != target || !dirty) return
            dirty = false
            pendingFlush?.cancel(false)
            pendingFlush = null
            ArrayList(ring)
        }
        writeSnapshot(target, snapshot)
    }

    /** Newest entries (oldest first) for the About page / diagnostic report. Never throws. */
    fun read(ctx: Context, limit: Int = MAX_ENTRIES): List<String> =
        readFromFile(file(ctx), limit)

    internal fun readFromFile(target: File, limit: Int = MAX_ENTRIES): List<String> {
        if (limit <= 0) return emptyList()
        return synchronized(lock) {
            try {
                ensureHydratedLocked(target)
                val size = ring.size
                if (size <= limit) {
                    ArrayList(ring)
                } else {
                    ring.toList().subList(size - limit, size)
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    /** Whole journal as one string (UI diagnostic copy/share). Never throws. */
    fun report(ctx: Context): String = read(ctx).joinToString("\n")

    /** Where the journal lives, for UI "open/export log" affordances. */
    fun path(ctx: Context): String = file(ctx).absolutePath

    /**
     * Log-safe form of a face key: `<wallet>|<type>:<identity>` (or the legacy `<type>:<identity>`).
     * Wallet + type stay readable for support; the identity (card number / AID / record id) becomes
     * `****` + its last 4 characters. The journal is exported in diagnostic reports, so raw keys
     * must never be written there.
     */
    fun maskKey(fileKey: String): String {
        val bar = fileKey.indexOf('|')
        val wallet = if (bar > 0) fileKey.substring(0, bar) else ""
        val inner = if (bar > 0) fileKey.substring(bar + 1) else fileKey
        val colon = inner.indexOf(':')
        val type = if (colon > 0) inner.substring(0, colon) else ""
        val id = (if (colon > 0) inner.substring(colon + 1) else inner).trim()
        val maskedId = when {
            id.isEmpty() -> "-"
            id.length <= 4 -> "****"
            else -> "****" + id.takeLast(4)
        }
        val core = if (type.isEmpty()) maskedId else "$type:$maskedId"
        return if (wallet.isEmpty()) core else "$wallet|$core"
    }

    /** Log-safe form of a face URL: scheme + host + path length + short hash; never query values. */
    fun maskUrl(raw: String?): String {
        if (raw.isNullOrBlank()) return "-"
        return try {
            val trimmed = raw.trim()
            val schemeSep = trimmed.indexOf("://")
            val scheme = if (schemeSep > 0) trimmed.substring(0, schemeSep) else ""
            val afterScheme = if (schemeSep > 0) trimmed.substring(schemeSep + 3) else trimmed
            val withoutQuery = afterScheme.substringBefore('?').substringBefore('#')
            val slashIdx = withoutQuery.indexOf('/')
            val host = if (schemeSep > 0) {
                if (slashIdx >= 0) withoutQuery.substring(0, slashIdx) else withoutQuery
            } else {
                ""
            }
            val path = if (schemeSep > 0) {
                if (slashIdx >= 0) withoutQuery.substring(slashIdx) else ""
            } else {
                withoutQuery
            }
            val digest = Hashing.sha256Hex(raw).take(10)
            "len=${raw.length} sha=$digest ${if (host.isEmpty()) "" else "$scheme://$host"} pathLen=${path.length}"
        } catch (_: Throwable) {
            "len=${raw.length}"
        }
    }

    internal fun resetForTest() {
        synchronized(lock) {
            pendingFlush?.cancel(false)
            pendingFlush = null
            loadedFile = null
            ring.clear()
            dirty = false
        }
    }

    private fun ensureHydratedLocked(target: File) {
        if (loadedFile == target) return
        // Flush previous target before switching (mostly relevant for tests).
        val prev = loadedFile
        if (prev != null && dirty) {
            val prevSnapshot = ArrayList(ring)
            dirty = false
            pendingFlush?.cancel(false)
            pendingFlush = null
            runCatching { writeSnapshot(prev, prevSnapshot) }
        }
        ring.clear()
        if (target.isFile) {
            runCatching {
                val lines = target.readLines(Charsets.UTF_8)
                val start = (lines.size - MAX_ENTRIES).coerceAtLeast(0)
                for (i in start until lines.size) {
                    val l = lines[i]
                    if (l.isNotEmpty()) ring.addLast(l)
                }
            }
        }
        loadedFile = target
        dirty = false
    }

    private fun scheduleFlushLocked(target: File) {
        val current = pendingFlush
        if (current != null && !current.isDone) return
        pendingFlush = runCatching {
            writerExecutor.schedule(
                { flushFileSync(target) },
                FLUSH_DEBOUNCE_MS,
                TimeUnit.MILLISECONDS,
            )
        }.getOrNull()
    }

    private fun writeSnapshot(target: File, lines: List<String>) {
        try {
            AtomicFiles.writeText(target, lines.joinToString("\n"))
        } catch (t: Throwable) {
            runCatching { Log.w(TAG, "oplog write failed", t) }
        }
    }

    private fun buildLine(source: String, action: String, detail: String, nowMs: Long): String {
        val ts = formatter.format(Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()))
        return "$ts|${sanitize(source)}|${sanitize(action)}|${sanitize(detail)}"
    }

    private fun sanitize(value: String): String =
        value.replace('|', '/').replace('\n', ' ').replace('\r', ' ').take(MAX_DETAIL)
}
