package com.cardpersonality.honor.hook.xiaomi

import java.io.File
import java.io.RandomAccessFile
import java.util.ArrayDeque
import java.util.zip.ZipFile

/**
 * Minimal, dependency-free DEX **class** index (NEW in 0.2.31).
 *
 * Why: the Xiaomi smart-card wallet (`com.miui.tsmclient` 26.10.09.4.f) is fully name-obfuscated.
 * `CustomGlideUrl` is `com.miui.tsmclient.util.o0` (DEX `source_file = CustomGlideUrl.java`) and
 * Glide's own classes are repackaged (`RequestManager` = `com.bumptech.glide.l`, `RequestBuilder` =
 * `com.bumptech.glide.k`), so every "look the class up by its name" strategy misses. The only stable
 * anchors are the `source_file` debug strings, which this index exposes.
 *
 * This file is deliberately **pure JVM** (no `android.*` imports) so it can be unit-tested on the
 * desktop with the real shipped APK (see `DexClassIndexTest`).
 *
 * What it parses (the minimum needed for class discovery):
 *  - `string_ids` (lazily decoded MUTF-8, cached per index build),
 *  - `type_ids` (descriptor string index),
 *  - `class_defs` (32 bytes each): `class_idx`, `superclass_idx`, `source_file_idx`.
 * Encoded `class_data` is intentionally NOT parsed: method discovery uses reflection on the loaded
 * classes, which is what the hook needs anyway.
 *
 * Failure policy: every I/O and parse failure is swallowed and recorded in [Stats.failedSources];
 * an index is always returned. Call it from a worker thread (typical cost: ~10–60 ms for the
 * three Xiaomi dex files on the analysis box; see [Stats.elapsedMs]).
 */
class DexClassIndex private constructor(
    private val refs: List<ClassRef>,
    private val byDescriptor: Map<String, ClassRef>,
    private val children: Map<String, List<ClassRef>>,
    val stats: Stats,
) {

    /** One `class_def_item` fact: descriptor, superclass descriptor, debug `source_file`. */
    data class ClassRef(
        /** DEX descriptor, e.g. `Lcom/miui/tsmclient/util/o0;`. */
        val descriptor: String,
        /** Superclass descriptor; null for `java/lang/Object` roots and malformed entries. */
        val superDescriptor: String?,
        /** DEX debug-info `source_file` string, e.g. `CustomGlideUrl.java`; may be null. */
        val sourceFile: String?,
        /** Dex file (or zip entry) this class came from, for diagnostics. */
        val dexName: String,
    ) {
        /** `com.miui.tsmclient.util.o0` form (what `Class.forName` wants). */
        fun binaryName(): String =
            if (descriptor.length >= 2 && descriptor.startsWith("L") && descriptor.endsWith(";")) {
                descriptor.substring(1, descriptor.length - 1).replace('/', '.')
            } else {
                descriptor.replace('/', '.')
            }
    }

    /** Discovery diagnostics; safe to embed verbatim in `engineStateJson()`. */
    data class Stats(
        val dexCount: Int,
        val classCount: Int,
        val elapsedMs: Long,
        val failedSources: List<String>,
    )

    val classes: List<ClassRef> get() = refs

    val classCount: Int get() = refs.size

    val dexCount: Int get() = stats.dexCount

    /** Looks a class up by descriptor (`Lx/Y;`) or by binary name (`x.Y`). */
    fun byName(name: String?): ClassRef? {
        if (name.isNullOrBlank()) return null
        return byDescriptor[normalizeDescriptor(name)]
    }

    /** All classes whose `source_file` satisfies [matcher] (e.g. `it == "CustomGlideUrl.java"`). */
    fun bySource(matcher: (String) -> Boolean): List<ClassRef> =
        refs.filter { ref -> ref.sourceFile?.let(matcher) == true }

    /** Source-file exact match convenience for diagnostics. */
    fun bySourceName(sourceFile: String): List<ClassRef> = bySource { it == sourceFile }

    /**
     * Transitive subclasses of [name] resolved through the index's own superclass chain (no class
     * loading involved — the subclass may not be loaded yet). The class itself is not included.
     */
    fun subclassesOf(name: String): List<ClassRef> {
        val root = normalizeDescriptor(name)
        val out = LinkedHashSet<ClassRef>()
        val queue = ArrayDeque<ClassRef>()
        children[root]?.let { queue.addAll(it) }
        while (queue.isNotEmpty()) {
            val ref = queue.removeFirst()
            if (!out.add(ref)) continue
            children[ref.descriptor]?.let { queue.addAll(it) }
        }
        return out.toList()
    }

    // ================================================================ construction

    companion object {
        /** Upper bound on dex blobs parsed from one APK/dir; real wallets ship 1–5. */
        private const val MAX_DEX_PER_INDEX = 32

        /** Marker so a mis-detected "dex" cannot spin forever on garbage input. */
        private const val DEX_MAGIC = "dex\n"

        private val CLASS_DEX_ENTRY = Regex("^classes\\d*\\.dex$")

        /**
         * Builds the index from the dex paths of [loader]'s `BaseDexClassLoader` (`pathList` →
         * `dexElements`). Never walks parent loaders: the app classloader already owns every wallet
         * dex, while parent loaders hold framework jars that are useless here.
         *
         * The element → file-path extraction has multiple fallbacks because the `Element` fields are
         * hidden APIs and vary across Android versions: `path` (String), `zip` (File),
         * `file` (File), `dexFile` (`DexFile#getName()` / `name` field).
         */
        fun fromClassLoader(loader: ClassLoader?): DexClassIndex {
            val started = System.nanoTime()
            val paths = LinkedHashSet<String>()
            try {
                if (loader != null) {
                    val pathList = field(loader.javaClass, "pathList")?.get(loader)
                    val elements = pathList?.let {
                        field(it.javaClass, "dexElements")?.get(it) as? Array<*>
                    }
                    if (elements != null) {
                        for (element in elements) {
                            element ?: continue
                            elementPath(element)?.let { paths.add(it) }
                        }
                    }
                }
            } catch (_: Throwable) {
            }
            return build(paths.map { File(it) }, started)
        }

        /** Explicit file variant (unit tests, diagnostics): accepts `.dex`, `.apk`, `.zip`, `.jar`. */
        fun fromFiles(files: List<File>): DexClassIndex = build(files, System.nanoTime())

        /** Parses one already-read dex blob (used by tests/instrumentation). */
        fun fromDexBytes(name: String, bytes: ByteArray): DexClassIndex {
            val started = System.nanoTime()
            val refs = try {
                DexReader(name, bytes).parse()
            } catch (_: Throwable) {
                emptyList<ClassRef>()
            }
            return finish(refs, dexCount = 1, started, emptyList())
        }

        private fun build(files: List<File>, started: Long): DexClassIndex {
            val refs = ArrayList<ClassRef>()
            val failed = ArrayList<String>()
            var dexCount = 0
            for (file in files) {
                if (dexCount >= MAX_DEX_PER_INDEX) break
                val parsed = try {
                    parseFile(file, failed)
                } catch (t: Throwable) {
                    failed.add(file.name + ": " + (t.javaClass.simpleName))
                    ParsedFile(0, emptyList())
                }
                if (parsed.dexCount == 0) continue
                dexCount += parsed.dexCount
                refs.addAll(parsed.refs)
            }
            return finish(refs, dexCount, started, failed)
        }

        private fun finish(
            refs: List<ClassRef>,
            dexCount: Int,
            started: Long,
            failed: List<String>,
        ): DexClassIndex {
            // Keep the first definition of a descriptor (duplicate definitions are not expected).
            val unique = LinkedHashMap<String, ClassRef>(refs.size * 2)
            for (ref in refs) {
                if (ref.descriptor.isEmpty()) continue
                unique.putIfAbsent(ref.descriptor, ref)
            }
            val byDescriptor = unique
            val children = HashMap<String, MutableList<ClassRef>>(unique.size)
            for (ref in unique.values) {
                val superDescriptor = ref.superDescriptor ?: continue
                children.getOrPut(superDescriptor) { ArrayList(2) }.add(ref)
            }
            val elapsedMs = (System.nanoTime() - started) / 1_000_000L
            return DexClassIndex(
                refs = unique.values.toList(),
                byDescriptor = byDescriptor,
                children = children,
                stats = Stats(
                    dexCount = dexCount,
                    classCount = unique.size,
                    elapsedMs = elapsedMs,
                    failedSources = failed.toList(),
                ),
            )
        }

        /** One parsed input: how many dex blobs it contributed and their class refs. */
        private data class ParsedFile(val dexCount: Int, val refs: List<ClassRef>)

        /** Parses one element path: raw dex bytes or every top-level `classes*.dex` in an archive. */
        private fun parseFile(file: File, failed: MutableList<String>): ParsedFile {
            if (!file.isFile || file.length() <= 0L) return ParsedFile(0, emptyList())
            val header = try {
                RandomAccessFile(file, "r").use { raf ->
                    val buf = ByteArray(4)
                    raf.readFully(buf)
                    buf
                }
            } catch (t: Throwable) {
                failed.add(file.name + ": " + t.javaClass.simpleName)
                return ParsedFile(0, emptyList())
            }
            val magic = String(header, Charsets.ISO_8859_1)
            if (magic == DEX_MAGIC) {
                val refs = try {
                    DexReader(file.name, file.readBytes()).parse()
                } catch (t: Throwable) {
                    failed.add(file.name + ": " + t.javaClass.simpleName)
                    emptyList()
                }
                return ParsedFile(if (refs.isEmpty()) 0 else 1, refs)
            }
            // Not a dex: try an archive (APK/JAR/ZIP) and read only its top-level dex entries.
            return try {
                ZipFile(file).use { zip ->
                    val refs = ArrayList<ClassRef>(4096)
                    var dexCount = 0
                    for (entry in zip.entries()) {
                        if (dexCount >= MAX_DEX_PER_INDEX) break
                        if (entry.isDirectory) continue
                        if (!CLASS_DEX_ENTRY.matches(entry.name)) continue
                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                        if (bytes.size < 8) continue
                        try {
                            refs.addAll(DexReader(file.name + "!" + entry.name, bytes).parse())
                            dexCount++
                        } catch (t: Throwable) {
                            failed.add(file.name + "!" + entry.name + ": " + t.javaClass.simpleName)
                        }
                    }
                    ParsedFile(dexCount, refs)
                }
            } catch (t: Throwable) {
                failed.add(file.name + ": " + t.javaClass.simpleName)
                ParsedFile(0, emptyList())
            }
        }

        /**
         * Element → dex file path. Hidden-API reflection with fallbacks:
         * `path` (String), `zip`/`file` (File), `dexFile` (`getName()` or `name` field).
         */
        private fun elementPath(element: Any): String? {
            val cls = element.javaClass
            field(cls, "path")?.let { f ->
                (f.get(element) as? String)?.takeIf { it.isNotBlank() }?.let { return it }
            }
            for (name in arrayOf("zip", "file")) {
                field(cls, name)?.let { f ->
                    (f.get(element) as? File)?.path?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
            field(cls, "dexFile")?.let { f ->
                val dexFile = f.get(element) ?: return@let
                try {
                    val m = dexFile.javaClass.getMethod("getName")
                    (m.invoke(dexFile) as? String)?.takeIf { it.isNotBlank() }?.let { return it }
                } catch (_: Throwable) {
                }
                field(dexFile.javaClass, "name")?.let { nf ->
                    (nf.get(dexFile) as? String)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
            return null
        }

        private fun field(clazz: Class<*>, name: String): java.lang.reflect.Field? {
            var c: Class<*>? = clazz
            var depth = 0
            while (c != null && depth < 8) {
                try {
                    return c.getDeclaredField(name).apply { isAccessible = true }
                } catch (_: Throwable) {
                }
                c = c.superclass
                depth++
            }
            return null
        }

        internal fun descriptorToBinary(descriptor: String): String =
            if (descriptor.length >= 2 && descriptor.startsWith("L") && descriptor.endsWith(";")) {
                descriptor.substring(1, descriptor.length - 1).replace('/', '.')
            } else {
                descriptor.replace('/', '.')
            }

        internal fun normalizeDescriptor(name: String): String = when {
            name.isEmpty() -> name
            name.startsWith("L") && name.endsWith(";") -> name
            else -> "L" + name.replace('.', '/') + ";"
        }
    }

    // ================================================================ dex table reader

    /**
     * Reads `string_ids` / `type_ids` / `class_defs` of one dex blob. Strings are decoded on first
     * use and cached (bounded by the string table size); the blob itself is released after [parse].
     */
    private class DexReader(private val name: String, private val bytes: ByteArray) {

        private val stringCount: Int
        private val stringIdsOff: Int
        private val typeCount: Int
        private val typeIdsOff: Int
        private val classDefsCount: Int
        private val classDefsOff: Int
        private val strings: Array<String?>
        private val types: Array<String?>
        private val typeStringIdx: IntArray

        init {
            require(bytes.size >= 0x70) { "dex too small" }
            require(String(bytes, 0, 4, Charsets.ISO_8859_1) == DEX_MAGIC) { "bad dex magic" }
            stringCount = u32(0x38)
            stringIdsOff = u32(0x3C)
            typeCount = u32(0x40)
            typeIdsOff = u32(0x44)
            classDefsCount = u32(0x60)
            classDefsOff = u32(0x64)
            require(stringCount >= 0 && typeCount >= 0 && classDefsCount >= 0) { "bad table sizes" }
            require(stringIdsOff >= 0 && stringIdsOff + 4L * stringCount <= bytes.size) { "string_ids out of range" }
            require(typeIdsOff >= 0 && typeIdsOff + 4L * typeCount <= bytes.size) { "type_ids out of range" }
            require(classDefsOff >= 0 && classDefsOff + 32L * classDefsCount <= bytes.size) { "class_defs out of range" }
            strings = arrayOfNulls(stringCount)
            types = arrayOfNulls(typeCount)
            typeStringIdx = IntArray(typeCount) { u32(typeIdsOff + 4 * it) }
        }

        fun parse(): List<ClassRef> {
            val out = ArrayList<ClassRef>(classDefsCount)
            for (i in 0 until classDefsCount) {
                val base = classDefsOff + 32 * i
                val classIdx = u32(base)
                val superIdx = u32(base + 8)
                val sourceIdx = u32(base + 16)
                val descriptor = type(classIdx)
                if (descriptor.isEmpty()) continue
                out.add(
                    ClassRef(
                        descriptor = descriptor,
                        superDescriptor = if (superIdx == NO_INDEX) null else type(superIdx).ifEmpty { null },
                        sourceFile = if (sourceIdx == NO_INDEX) null else string(sourceIdx).ifEmpty { null },
                        dexName = name,
                    ),
                )
            }
            return out
        }

        private fun type(idx: Int): String {
            if (idx < 0 || idx >= typeCount) return ""
            types[idx]?.let { return it }
            val strIdx = typeStringIdx[idx]
            val value = string(strIdx)
            types[idx] = value
            return value
        }

        /** Decodes one string_ids entry: uleb128 utf16 length followed by NUL-terminated MUTF-8. */
        private fun string(idx: Int): String {
            if (idx < 0 || idx >= stringCount) return ""
            strings[idx]?.let { return it }
            val dataOff = u32(stringIdsOff + 4 * idx)
            if (dataOff <= 0 || dataOff >= bytes.size) {
                strings[idx] = ""
                return ""
            }
            val value = try {
                val (_, start) = uleb(dataOff)
                var end = start
                while (end < bytes.size && bytes[end] != 0.toByte()) end++
                String(bytes, start, end - start, Charsets.UTF_8)
            } catch (_: Throwable) {
                ""
            }
            strings[idx] = value
            return value
        }

        private fun u32(offset: Int): Int {
            if (offset < 0 || offset + 4 > bytes.size) return -1
            return (bytes[offset].toInt() and 0xFF) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 3].toInt() and 0xFF) shl 24)
        }

        private fun uleb(offset: Int): Pair<Int, Int> {
            var o = offset
            var result = 0
            var shift = 0
            while (true) {
                require(o < bytes.size) { "uleb past end" }
                val b = bytes[o].toInt() and 0xFF
                o++
                result = result or ((b and 0x7F) shl shift)
                if (b < 0x80) return result to o
                shift += 7
                require(shift <= 28) { "uleb too long" }
            }
        }

        companion object {
            private const val NO_INDEX = -1
        }
    }
}
