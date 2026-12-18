package com.cardpersonality.honor.hook

/** Shared Base64 (NO_WRAP) codec for hook bridges and loopback servers. */
internal object BridgeCodec {
    fun encode(bytes: ByteArray): String =
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

    fun decode(text: String): ByteArray? = try {
        android.util.Base64.decode(text, android.util.Base64.NO_WRAP)
    } catch (_: Throwable) {
        null
    }
}
