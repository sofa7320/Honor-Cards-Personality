package com.cardpersonality.honor.hook

/**
 * Uniform per-wallet hook-engine contract (honor / oppo / xiaomi each live in their own
 * subpackage and are wired through [XposedDispatch]'s registry).
 *
 * Keeping a single install signature lets the dispatch table map wallet-kind -> engine without
 * per-wallet branching, so adding a wallet family is one registry entry plus one subpackage.
 * Implementations must be fail-open: any hook failure leaves the wallet working.
 */
interface WalletFaceEngine {
    fun install(classLoader: ClassLoader, processName: String?, walletPackage: String)
}
