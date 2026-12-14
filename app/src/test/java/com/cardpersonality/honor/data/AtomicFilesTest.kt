package com.cardpersonality.honor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class AtomicFilesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `writeText creates parent directories and overwrites atomically`() {
        val target = File(tempFolder.root, "nested/sub/config.json")
        assertTrue(AtomicFiles.writeText(target, """{"v":1}"""))
        assertEquals("""{"v":1}""", target.readText(Charsets.UTF_8))

        assertTrue(AtomicFiles.writeText(target, """{"v":2}"""))
        assertEquals("""{"v":2}""", target.readText(Charsets.UTF_8))

        val leftovers = target.parentFile!!.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("Expected no temp files left behind, found $leftovers", leftovers.isEmpty())
    }

    @Test
    fun `writeStream cleans temp file and preserves previous content on failure`() {
        val target = File(tempFolder.root, "state.json")
        AtomicFiles.writeText(target, "original")

        var threw = false
        try {
            AtomicFiles.writeStream(target) { out ->
                out.write("partial".toByteArray(Charsets.UTF_8))
                throw IOException("simulated failure")
            }
        } catch (_: IOException) {
            threw = true
        }

        assertTrue(threw)
        assertEquals("original", target.readText(Charsets.UTF_8))
        val leftovers = tempFolder.root.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertFalse(leftovers.isNotEmpty())
    }

    @Test
    fun `concurrent writes to same file never leave partial content`() {
        val target = File(tempFolder.root, "concurrent.txt")
        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = (1..40).map { idx ->
                Callable {
                    val payload = "ENTRY_" + idx.toString().padStart(4, '0') + "_" + "X".repeat(256)
                    AtomicFiles.writeText(target, payload)
                }
            }
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdownNow()
        }
        val finalText = target.readText(Charsets.UTF_8)
        assertTrue(finalText.startsWith("ENTRY_"))
        assertEquals(6 + 4 + 1 + 256, finalText.length)
    }
}
