package com.cardpersonality.honor.data.bridge

import android.content.Context
import com.cardpersonality.honor.data.AtomicFiles
import java.io.File

/**
 * r20: per-process LSPosed/module log snapshots pushed from the wallet processes (bridge LSPLOG
 * frame / provider pushLspLog call). Latest snapshot replaces the previous one: logcat -d already
 * returns the whole readable buffer, appending would duplicate every line on each 60s push.
 */
object LspLogStore {
    private const val DIR = "lsp-log"
    private const val MAX_BYTES = 256 * 1024

    fun save(ctx: Context, process: String, text: String) {
        try {
            if (text.isBlank()) return
            val dir = File(ctx.filesDir, DIR)
            dir.mkdirs()
            val name = process.replace(Regex("[^A-Za-z0-9._:-]"), "_").ifBlank { "unknown" }
            val capped = if (text.length > MAX_BYTES) text.substring(text.length - MAX_BYTES) else text
            AtomicFiles.writeText(File(dir, "$name.txt"), capped)
        } catch (_: Throwable) {
        }
    }

    fun snapshots(ctx: Context): List<Pair<String, File>> = try {
        File(ctx.filesDir, DIR).listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.map { it.name.removeSuffix(".txt") to it }
            ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    fun tail(file: File, lines: Int): List<String> = try {
        file.readText().lineSequence().filter { it.isNotBlank() }.toList().takeLast(lines)
    } catch (_: Throwable) {
        emptyList()
    }
}
