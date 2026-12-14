package com.cardpersonality.honor.hook.xiaomi

/**
 * Pure-JVM admission policy for Xiaomi face replacement (review P1, second pass 2026-12-14).
 *
 * `CustomGlideUrl` (`com.miui.tsmclient.util.o0.i`) is the wallet's **generic image entry** — 39 call
 * sites load card faces, banners, bulletin icons, cashier row icons, preference icons and more. So a
 * URL that merely passes through the hook is *not* evidence of a card face, and neither is the shape
 * of the URL: every `*.png` banner would pass any "looks like artwork" heuristic.
 *
 * Admission therefore requires **positive evidence only**:
 *  - `observedFromCardGetter`: the URL was returned by a hooked card-art getter (`CardInfo`,
 *    its subclasses, or the car-key `Product`) — see `XiaomiFaceHookEngine.reportCardInfo`;
 *  - `exactPushedFaceUrl`: the panel pushed a face for exactly this URL (`faceUrl` alias);
 *  - `previouslyRecorded`: an earlier pass already stored the card — only the two positive paths
 *    above ever write the alias map, so this cannot be used to launder an unknown URL.
 *
 * The old "known" flag was self-referential: a heuristic-admitted URL was recorded and then looked
 * "known" on its second load, unlocking type-default faces. This policy has no heuristic input at
 * all, so repeating an unknown URL never changes its verdict.
 */
internal object XiaomiFacePolicy {

    /** Whether a URL may be recorded as a card and/or replaced. */
    fun isCardCandidate(
        observedFromCardGetter: Boolean,
        exactPushedFaceUrl: Boolean,
        previouslyRecorded: Boolean,
    ): Boolean = observedFromCardGetter || exactPushedFaceUrl || previouslyRecorded

    /**
     * A "按卡类型默认卡面" (type-default) may only stand in for a URL that a real card-art getter
     * returned. Exact pushed-faceUrl matches and previously recorded URLs do not unlock the whole
     * type.
     */
    fun allowTypeDefault(observedFromCardGetter: Boolean): Boolean = observedFromCardGetter
}
