package io.github.ohmynfccard.hook.oppo

import io.github.ohmynfccard.data.Hashing
import io.github.ohmynfccard.hook.CardIdentity
import java.net.URLDecoder

/** 注册 URL 到身份映射 */
internal fun HookState.aliasUrl(url: String, identity: CardIdentity) {
    urlToIdentity[url] = identity
    normalizeUrl(url)?.let { urlToIdentity[it] = identity }
}

/** 标准化 URL */
internal fun normalizeUrl(raw: String): String? {
    var s = raw.trim()
    if (s.isEmpty()) return null
    if (s.startsWith("file://")) s = s.removePrefix("file://")
    val q = s.indexOf('?')
    if (q > 0) s = s.substring(0, q)
    s = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: Throwable) {
        s
    }
    return s.trim().ifEmpty { null }
}

/** 是否 http/https 远程地址 */
internal fun isHttpUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

/** 只保留 http/https 远程卡面地址 */
internal fun sanitizedFaceUrl(url: String?): String? {
    if (url == null) return null
    val norm = normalizeUrl(url) ?: return null
    return if (isHttpUrl(norm)) norm else null
}

/** 用于去重的 URL 键 */
internal fun dedupeUrl(raw: String?): String? {
    val v = raw?.trim().orEmpty()
    if (v.isEmpty() || v == "null") return null
    return try {
        URLDecoder.decode(v, "UTF-8")
            .substringBefore('?')
            .substringBefore('#')
            .removePrefix("file://")
            .lowercase()
            .takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
        v.lowercase()
    }
}

/** 日志脱敏 */
internal fun maskUrl(url: String): String {
    return try {
        val host = try {
            android.net.Uri.parse(url).host ?: ""
        } catch (_: Throwable) {
            ""
        }
        "len=${url.length} host=$host sha=${sha256Hex(url).take(10)}"
    } catch (_: Throwable) {
        "len=${url.length}"
    }
}

/** 计算 SHA-256 十六进制串，失败时退化为 hashCode hex */
internal fun sha256Hex(text: String): String = try {
    Hashing.sha256Hex(text)
} catch (_: Throwable) {
    Integer.toHexString(text.hashCode())
}
