package io.github.ohmynfccard.data

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared crash-safe atomic file helpers used across persistence, bridge, provider and cache paths.
 *
 * Uses a per-write unique temporary filename in the same parent directory so concurrent writers
 * never collide on a shared `<name>.tmp` path, then atomically renames into place.
 */
object AtomicFiles {
    private val seq = AtomicLong(0L)

    fun writeText(target: File, text: String): Boolean =
        writeBytes(target, text.toByteArray(Charsets.UTF_8))

    fun writeBytes(target: File, bytes: ByteArray): Boolean =
        writeStream(target) { out -> out.write(bytes) }

    inline fun writeStream(target: File, writer: (OutputStream) -> Unit): Boolean {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = tempFileFor(target)
        return try {
            FileOutputStream(tmp).use { out ->
                writer(out)
                out.flush()
            }
            replace(tmp, target)
        } catch (t: Throwable) {
            try { tmp.delete() } catch (_: Throwable) {}
            throw t
        }
    }

    fun replace(tmp: File, target: File): Boolean {
        if (tmp.renameTo(target)) return true
        // Windows / some FUSE filesystems require removing the destination before rename.
        if (target.exists()) {
            target.delete()
            if (tmp.renameTo(target)) return true
        }
        return try {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
            true
        } catch (_: Throwable) {
            try { tmp.delete() } catch (_: Throwable) {}
            false
        }
    }

    fun tempFileFor(target: File): File {
        val id = seq.incrementAndGet()
        @Suppress("DEPRECATION")
        val tid = Thread.currentThread().id
        return File(target.parentFile, ".${target.name}.${tid}.${id}.tmp")
    }
}
