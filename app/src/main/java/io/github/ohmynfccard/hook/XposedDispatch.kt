package io.github.ohmynfccard.hook

import io.github.ohmynfccard.hook.honor.FaceHookEngine
import io.github.ohmynfccard.hook.oppo.OppoFaceHookEngine
import io.github.ohmynfccard.hook.xiaomi.XiaomiFaceHookEngine

/**
 * Round-22: shared wallet-hook dispatch used by the API-102 module entry.
 *

 *  - entry `Xposed102Entry` (libxposed API 102, META-INF/xposed metadata)
 *
 * The dispatch is framework-agnostic: hook calls go to the internal API-102 HookBridge.
 * (see `io.github.ohmynfccard.hook.api`).

 */
internal object XposedDispatch {

    /** Wallet-kind -> engine registry; adding a family is one entry here plus one subpackage. */
    private val ENGINES: Map<String, WalletFaceEngine> = mapOf(
        Wallets.KIND_HONOR to object : WalletFaceEngine {
            override fun install(classLoader: ClassLoader, processName: String?, walletPackage: String) {
                FaceHookEngine.install(classLoader, processName, walletPackage)
            }
        },
        Wallets.KIND_XIAOMI to object : WalletFaceEngine {
            override fun install(classLoader: ClassLoader, processName: String?, walletPackage: String) {
                XiaomiFaceHookEngine.install(classLoader, processName, walletPackage)
            }
        },
        Wallets.KIND_OPPO to object : WalletFaceEngine {
            override fun install(classLoader: ClassLoader, processName: String?, walletPackage: String) {
                OppoFaceHookEngine.install(classLoader, processName, walletPackage)
            }
        },
    )

    fun dispatch(packageName: String?, processName: String?, classLoader: ClassLoader) {
        try {
            val pkg = packageName ?: return
            val proc = processName ?: ""
            val wallet = Wallets.target(pkg)
            if (wallet != null) {
                HLog.i("${HLog.ALIVE} wallet=${wallet.kind} pkg=$pkg proc=$proc")
                ProviderClient.logOp("hook", "init", "wallet=${wallet.kind} pkg=$pkg proc=$proc")
                ENGINES[wallet.kind]?.install(classLoader, proc, wallet.pkg)
            } else {
                HLog.lim("loaded_$pkg", 1) { "${HLog.ALIVE} pkg=$pkg proc=$proc" }
            }
        } catch (t: Throwable) {
            try {
                HLog.e("dispatch failed for $packageName", t)
            } catch (_: Throwable) {
            }
        }
    }
}
