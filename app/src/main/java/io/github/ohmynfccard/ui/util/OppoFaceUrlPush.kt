package io.github.ohmynfccard.ui.util

import android.content.Context
import io.github.ohmynfccard.data.CardKey
import io.github.ohmynfccard.data.FaceRepository
import io.github.ohmynfccard.data.OpLog
import io.github.ohmynfccard.data.WalletScope

/**
 * Round 23: OPPO cards are replaced by matching the wallet's original face URL (the reported
 * identity may differ from the NFC identity the wallet renders). [FaceRepository.saveCard] already
 * looks the faceUrl up from the latest report and includes it in the bridge PUT; this helper is an
 * explicit, UI-originated fallback that re-sends the exact [faceUrl] carried by the edited card so
 * a stale/missing report entry cannot silently drop the URL-fallback match.
 */
object OppoFaceUrlPush {

    fun push(ctx: Context, key: CardKey, walletPackage: String?, faceUrl: String?) {
        if (faceUrl.isNullOrBlank()) return
        val wallet = WalletScope.normalize(walletPackage)
        if (!WalletScope.isOppo(wallet)) return
        try {
            val version = FaceRepository.cardVersion(ctx, key.type, key.id, wallet)
            if (version <= 0) return
            val export = FaceRepository.exportFileFor(ctx, key.type, key.id, wallet)
                ?: return
            if (!export.isFile || export.length() == 0L) return
            val scoped = WalletScope.configFileKey(key, wallet)
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.ensureStarted(ctx)
            io.github.ohmynfccard.data.bridge.PanelBridgeServer.pushFace(
                ctx,
                scoped,
                version,
                export.readBytes(),
                faceUrl,
            )
            OpLog.record(
                ctx,
                "ui",
                "push-face-url",
                "key=${OpLog.maskKey(scoped)} v=$version url=${OpLog.maskUrl(faceUrl)}",
            )
        } catch (_: Throwable) {
        }
    }
}
