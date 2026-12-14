package com.cardpersonality.honor.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class OpLogTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @After
    fun tearDown() {
        OpLog.resetForTest()
    }

    @Test
    fun `ring buffer enforces MAX_ENTRIES and persists across rehydration`() {
        val file = File(tempFolder.root, "oplog.txt")
        for (i in 1..350) {
            OpLog.recordToFile(file, "bridge", "evt", "seq=$i", nowMs = 1_700_000_000_000L + i * 1000L)
        }
        val live = OpLog.readFromFile(file, OpLog.MAX_ENTRIES)
        assertEquals(OpLog.MAX_ENTRIES, live.size)
        assertTrue(live.first().endsWith("|seq=51"))
        assertTrue(live.last().endsWith("|seq=350"))

        OpLog.flushFileSync(file)
        OpLog.resetForTest()

        val rehydrated = OpLog.readFromFile(file, 10)
        assertEquals(10, rehydrated.size)
        assertTrue(rehydrated.first().endsWith("|seq=341"))
        assertTrue(rehydrated.last().endsWith("|seq=350"))
    }

    @Test
    fun `concurrent recording is thread-safe and formats timestamps cleanly`() {
        val file = File(tempFolder.root, "oplog_concurrent.txt")
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..8).map { worker ->
                Callable {
                    for (i in 1..40) {
                        OpLog.recordToFile(file, "w$worker", "act", "msg=$i|pipe\nline")
                    }
                }
            }
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdownNow()
        }
        val entries = OpLog.readFromFile(file, OpLog.MAX_ENTRIES)
        assertEquals(OpLog.MAX_ENTRIES, entries.size)
        for (line in entries) {
            val parts = line.split('|')
            assertEquals("Expected 4 pipe-delimited fields: $line", 4, parts.size)
            assertTrue("Expected yyyy-MM-dd HH:mm:ss timestamp: ${parts[0]}", parts[0].matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")))
        }
    }

    @Test
    fun `maskKey and maskUrl scrub sensitive identities and queries including CJK paths`() {
        assertEquals("com.miui.tsmclient|bank:****1001", OpLog.maskKey("com.miui.tsmclient|bank:m_9988771001"))
        assertEquals("access:****", OpLog.maskKey("access:1234"))

        val masked = OpLog.maskUrl("https://cnbj1.fds.api.xiaomi.com/door_card/小区.png?token=secret123&sig=abc")
        assertTrue(masked.contains("https://cnbj1.fds.api.xiaomi.com"))
        assertFalse(masked.contains("secret123"))
        assertFalse(masked.contains("小区"))
    }
}
