package com.cardpersonality.honor.hook

import java.util.concurrent.TimeUnit

/**
 * r20: self-collect the LSPosed/module log lines from inside the wallet process.
 *
 * LSPosed writes module log() lines to logcat with the HOST process uid (tag LSPosedFramework,
 * message carries "[com.cardpersonality.honor,...]"), and HLog writes tag CARD_PERSONALITY.
 * Android allows a process to read its own uid's logcat without any permission, so the panel can
 * show module-related LSPosed logs without the owner manually pulling /data/adb/lspd/log.
 * Lines written by other uids (system_server framework lines, other apps) are not returned and
 * are additionally filtered out by [filterLines].
 */
object LspLogCollector {
    /** Keep only lines about this module; pure logic, JVM-testable. */
    fun filterLines(lines: List<String>, maxLines: Int): List<String> =
        lines.filter { it.contains("CARD_PERSONALITY") || it.contains("com.cardpersonality.honor") }
            .takeLast(maxLines)

    /** Dump the readable logcat subset; empty string on any failure (fail-open). */
    fun collect(maxLines: Int = 400): String = try {
        val proc = Runtime.getRuntime().exec(
            arrayOf("logcat", "-d", "-v", "threadtime", "-s", "CARD_PERSONALITY:V", "LSPosedFramework:V"),
        )
        val text = proc.inputStream.bufferedReader().use { it.readText() }
        if (!proc.waitFor(3, TimeUnit.SECONDS)) proc.destroy()
        filterLines(text.lineSequence().toList(), maxLines).joinToString("\n")
    } catch (_: Throwable) {
        ""
    }
}
