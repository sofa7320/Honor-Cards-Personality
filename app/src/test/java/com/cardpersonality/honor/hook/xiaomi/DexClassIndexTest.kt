package com.cardpersonality.honor.hook.xiaomi

import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Desktop (JVM) verification of [DexClassIndex] against the **real shipped wallet APK**.
 *
 * This exists because the Xiaomi port cannot be device-verified in this environment (no Xiaomi
 * phone). The one thing that can be proven without a device is the part that actually broke:
 * *discovering the obfuscated hook targets*. In `com.miui.tsmclient` 26.10.09.4.f
 * `CustomGlideUrl` is `com.miui.tsmclient.util.o0` and Glide's `RequestManager` is
 * `com.bumptech.glide.l`, so name-based lookups miss; the DEX `source_file` anchors are what the
 * engine now keys on. If this test fails, the engine's discovery is broken for the shipped APK and
 * the hook will silently do nothing on device.
 *
 * The APK lives outside the module (`多端适配/小米智能卡.apk`), so the test locates it by walking up
 * from the Gradle test working directory. When the file is absent the test is skipped (assumption)
 * rather than failing, so CI without the vendor APK stays green.
 */
class DexClassIndexTest {

    private fun locateWalletApk(): File? {
        val override = System.getProperty("xiaomi.apk") ?: System.getenv("XIAOMI_APK")
        if (!override.isNullOrBlank()) return File(override).takeIf { it.isFile }

        var dir: File? = File("").absoluteFile
        var depth = 0
        while (dir != null && depth < 6) {
            val candidate = File(dir, "多端适配/小米智能卡.apk")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
            depth++
        }
        return null
    }

    @Test
    fun `locates CustomGlideUrl and RequestManager by dex source file`() {
        val apk = locateWalletApk()
        assumeTrue("小米智能卡.apk not present; skipping shipped-APK discovery test", apk != null)
        val file = apk!!

        val started = System.currentTimeMillis()
        val index = DexClassIndex.fromFiles(listOf(file))
        val elapsed = System.currentTimeMillis() - started
        println(
            "[DexClassIndexTest] dex=${index.dexCount} classes=${index.classCount} " +
                "elapsed=${index.stats.elapsedMs}ms (wall ${elapsed}ms) " +
                "failed=${index.stats.failedSources}",
        )

        // 1) The archive really is parsed (3 dex files, thousands of classes).
        assertTrue("dex count should be >= 3, was ${index.dexCount}", index.dexCount >= 3)
        assertTrue("class count too small: ${index.classCount}", index.classCount >= 5000)

        // 2) CustomGlideUrl is found by source_file, not by name, and it lives in the wallet package.
        val custom = index.bySourceName("CustomGlideUrl.java")
        assertTrue("no class with source_file=CustomGlideUrl.java", custom.isNotEmpty())
        assertEqualsOne("CustomGlideUrl.java", custom.size)
        val customRef = custom.first()
        println("[DexClassIndexTest] CustomGlideUrl -> ${customRef.binaryName()} (${customRef.dexName})")
        assertTrue(
            "CustomGlideUrl should be in com.miui.tsmclient, was ${customRef.binaryName()}",
            customRef.binaryName().startsWith("com.miui.tsmclient."),
        )

        // 3) Its superclass is Glide's GlideUrl (also only identifiable by source_file).
        val superRef = index.byName(customRef.superDescriptor)
        assertNotNull("superclass ${customRef.superDescriptor} missing from index", superRef)
        println(
            "[DexClassIndexTest] super -> ${superRef!!.binaryName()} " +
                "source=${superRef.sourceFile}",
        )
        assertTrue(
            "superclass source should be GlideUrl.java, was ${superRef.sourceFile}",
            superRef.sourceFile == "GlideUrl.java",
        )

        // 4) Glide's RequestManager is discoverable too (fallback hook: load(Object) argument swap).
        val requestManager = index.bySourceName("RequestManager.java")
        assertTrue("no class with source_file=RequestManager.java", requestManager.isNotEmpty())
        println("[DexClassIndexTest] RequestManager -> ${requestManager.map { it.binaryName() }}")

        // 5) CardInfo subclasses exist (card name/type enrichment path).
        val cardInfo = index.byName("com.miui.tsmclient.entity.CardInfo")
        assertNotNull("CardInfo entity class missing", cardInfo)
        val subclasses = index.subclassesOf("com.miui.tsmclient.entity.CardInfo")
        assertTrue("no CardInfo subclasses in index", subclasses.isNotEmpty())
        println(
            "[DexClassIndexTest] CardInfo subclasses=${subclasses.size} " +
                "sample=${subclasses.take(5).map { it.binaryName() }}",
        )

        // 6) r3: the two card-list binders the engine attaches binding-context hooks to are found
        //    by their source_file anchors (the outer classes, even though inner classes share it).
        val adapters = index.bySourceName("CleanCardListAdapter.java")
        val childAdapters = index.bySourceName("ChildCardListAdapter.java")
        val slides = index.bySourceName("SlideView.java")
        println("[DexClassIndexTest] CleanCardListAdapter.java -> ${adapters.map { it.binaryName() }}")
        println("[DexClassIndexTest] ChildCardListAdapter.java -> ${childAdapters.map { it.binaryName() }}")
        println("[DexClassIndexTest] SlideView.java -> ${slides.map { it.binaryName() }}")
        assertTrue(
            "outer adapter z7.a not found by CleanCardListAdapter.java",
            adapters.any { it.binaryName() == "z7.a" },
        )
        assertTrue(
            "outer child adapter r3 not found by ChildCardListAdapter.java",
            childAdapters.any { it.binaryName() == "com.miui.tsmclient.ui.r3" },
        )
        assertTrue(
            "SlideView class not found by SlideView.java",
            slides.any { it.binaryName() == "com.miui.tsmclient.ui.widget.SlideView" },
        )

        // 7) The worker-thread budget the engine assumes (< 400 ms on device) is not wildly off on
        //    a desktop JVM; allow generous headroom because JIT/warm-up differs.
        assertTrue("index build unexpectedly slow: ${index.stats.elapsedMs}ms", index.stats.elapsedMs < 4_000)
    }

    private fun assertEqualsOne(label: String, actual: Int) {
        assertTrue("expected exactly one $label class, was $actual", actual == 1)
    }
}
