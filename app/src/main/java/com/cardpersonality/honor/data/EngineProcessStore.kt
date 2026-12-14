package com.cardpersonality.honor.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Single source of truth for per-process hook heartbeats (`oppo_engine_processes.json`) and
 * legacy single-state diagnostics (`oppo_engine.json`), shared by both [com.cardpersonality.honor.FaceProvider]
 * and [com.cardpersonality.honor.data.bridge.PanelBridgeServer].
 *
 * Keeps an mtime+length-validated in-memory cache under a dedicated lock so concurrent heartbeats
 * and diagnostic queries never race on disk or repeatedly re-parse JSON.
 */
object EngineProcessStore {
    const val PROCESS_STATE_FILE = "oppo_engine_processes.json"
    const val LEGACY_ENGINE_STATE_FILE = "oppo_engine.json"

    private val lock = Any()

    @Volatile
    private var cachedFile: File? = null

    @Volatile
    private var cachedStamp: Long = -1L

    @Volatile
    private var cachedLength: Long = -1L

    @Volatile
    private var cachedMap: LinkedHashMap<String, JSONObject>? = null

    data class HeartbeatResult(
        val processName: String,
        val walletSource: String,
        val armed: Boolean,
        val installedCount: Int,
    )

    fun processFile(ctx: Context): File = File(ctx.filesDir, PROCESS_STATE_FILE)

    fun legacyStateFile(ctx: Context): File = File(ctx.filesDir, LEGACY_ENGINE_STATE_FILE)

    /**
     * Merges a single wallet process heartbeat into `oppo_engine_processes.json` (and optionally
     * updates the legacy `oppo_engine.json` file). Thread-safe and atomic.
     */
    fun recordHeartbeat(
        ctx: Context,
        json: String,
        updateLegacy: Boolean = false,
    ): HeartbeatResult? = recordHeartbeatToFile(
        processFile = processFile(ctx),
        legacyFile = if (updateLegacy) legacyStateFile(ctx) else null,
        json = json,
    )

    internal fun recordHeartbeatToFile(
        processFile: File,
        legacyFile: File?,
        json: String,
        nowMs: Long = System.currentTimeMillis(),
    ): HeartbeatResult? {
        return try {
            val obj = JSONObject(json)
            val processName = obj.optString("processName").ifBlank { "default" }
            obj.put("processName", processName)
            obj.put("lastSeen", nowMs)

            synchronized(lock) {
                val map = loadMapLocked(processFile)
                map[processName] = obj
                persistMapLocked(processFile, map)
                if (legacyFile != null) {
                    runCatching { AtomicFiles.writeText(legacyFile, json) }
                }
            }

            HeartbeatResult(
                processName = processName,
                walletSource = walletSourceOf(obj),
                armed = obj.optBoolean("armed", false),
                installedCount = obj.optInt("installedCount", 0),
            )
        } catch (_: Throwable) {
            null
        }
    }

    /** Saves raw legacy engine diagnostics JSON (used by FaceProvider `CALL_REPORT`). */
    fun saveLegacyState(ctx: Context, json: String) {
        try {
            AtomicFiles.writeText(legacyStateFile(ctx), json)
        } catch (_: Throwable) {
        }
    }

    /**
     * Returns merged engine state JSON: freshest process's flat fields (for backward compatibility)
     * plus `processes` sorted by `lastSeen` desc, plus optional extra bridge fields.
     */
    fun mergedStateJson(
        ctx: Context,
        extraFields: (JSONObject) -> Unit = {},
    ): String = mergedStateJsonFromFile(processFile(ctx), extraFields)

    internal fun mergedStateJsonFromFile(
        processFile: File,
        extraFields: (JSONObject) -> Unit = {},
    ): String {
        return try {
            val entries = synchronized(lock) {
                loadMapLocked(processFile).values
                    .map { JSONObject(it.toString()) }
                    .sortedByDescending { it.optLong("lastSeen", 0L) }
            }
            val processes = JSONArray()
            entries.forEach { processes.put(it) }

            val merged = JSONObject()
            val freshest = entries.firstOrNull()
            if (freshest != null) {
                val keys = freshest.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k == "processes") continue
                    merged.put(k, freshest.get(k))
                }
            } else {
                merged.put("installed", false)
            }
            merged.put("processes", processes)
            merged.put("lastHeartbeatProcess", freshest?.optString("processName").orEmpty())
            merged.put("heartbeatSent", freshest != null)
            extraFields(merged)
            merged.toString()
        } catch (_: Throwable) {
            "{}"
        }
    }

    /** Returns the sorted per-process heartbeat array directly without re-parsing merged JSON. */
    fun processes(ctx: Context): JSONArray {
        return try {
            val entries = synchronized(lock) {
                loadMapLocked(processFile(ctx)).values
                    .map { JSONObject(it.toString()) }
                    .sortedByDescending { it.optLong("lastSeen", 0L) }
            }
            JSONArray().apply { entries.forEach { put(it) } }
        } catch (_: Throwable) {
            JSONArray()
        }
    }

    internal fun walletSourceOf(obj: JSONObject): String {
        val kind = obj.optString("walletKind")
            .ifBlank { obj.optString("walletPackage") }
        return when {
            kind == "xiaomi" || kind == WalletScope.XIAOMI -> "xiaomi"
            kind == "honor" || kind == WalletScope.HONOR -> "hook"
            else -> "oppo"
        }
    }

    internal fun clearCacheForTest() {
        synchronized(lock) {
            cachedFile = null
            cachedStamp = -1L
            cachedLength = -1L
            cachedMap = null
        }
    }

    private fun loadMapLocked(file: File): LinkedHashMap<String, JSONObject> {
        val exists = file.isFile
        val stamp = if (exists) file.lastModified() else 0L
        val length = if (exists) file.length() else 0L
        val cached = cachedMap
        if (cached != null && cachedFile == file && stamp == cachedStamp && length == cachedLength) {
            return cached
        }
        val parsed = LinkedHashMap<String, JSONObject>()
        if (exists) {
            try {
                val root = JSONObject(file.readText(Charsets.UTF_8))
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    root.optJSONObject(key)?.let { parsed[key] = it }
                }
            } catch (_: Throwable) {
            }
        }
        cachedFile = file
        cachedStamp = stamp
        cachedLength = length
        cachedMap = parsed
        return parsed
    }

    private fun persistMapLocked(file: File, map: LinkedHashMap<String, JSONObject>) {
        val root = JSONObject()
        map.forEach { (k, v) -> root.put(k, v) }
        AtomicFiles.writeText(file, root.toString())
        cachedFile = file
        cachedStamp = if (file.isFile) file.lastModified() else System.currentTimeMillis()
        cachedLength = if (file.isFile) file.length() else 0L
        cachedMap = map
    }
}
