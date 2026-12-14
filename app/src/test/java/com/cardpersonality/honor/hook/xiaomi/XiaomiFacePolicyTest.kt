package com.cardpersonality.honor.hook.xiaomi

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the review-P1 (second pass) admission decision for the generic `CustomGlideUrl` image
 * funnel. Pure JVM — no Android/APK needed.
 */
class XiaomiFacePolicyTest {

    @Test
    fun `unknown url is never a card candidate`() {
        // e.g. a banner / bulletin icon / preference icon passing through o0.i(url)
        assertFalse(
            XiaomiFacePolicy.isCardCandidate(
                observedFromCardGetter = false,
                exactPushedFaceUrl = false,
                previouslyRecorded = false,
            ),
        )
    }

    @Test
    fun `repeated observations of an unknown url cannot escalate - no heuristic input exists`() {
        // Regression for the self-referential "known" bug: a URL admitted only by its shape used to
        // be recorded and then counted as known on the second load. The policy has no URL-shape
        // input, so observing it any number of times keeps the answer false.
        repeat(5) {
            assertFalse(
                XiaomiFacePolicy.isCardCandidate(
                    observedFromCardGetter = false,
                    exactPushedFaceUrl = false,
                    previouslyRecorded = false,
                ),
            )
            assertFalse(XiaomiFacePolicy.allowTypeDefault(observedFromCardGetter = false))
        }
    }

    @Test
    fun `url returned by a card-art getter is admitted and unlocks type default`() {
        assertTrue(
            XiaomiFacePolicy.isCardCandidate(
                observedFromCardGetter = true,
                exactPushedFaceUrl = false,
                previouslyRecorded = false,
            ),
        )
        assertTrue(XiaomiFacePolicy.allowTypeDefault(observedFromCardGetter = true))
    }

    @Test
    fun `exact pushed faceUrl is admitted without unlocking type default`() {
        assertTrue(
            XiaomiFacePolicy.isCardCandidate(
                observedFromCardGetter = false,
                exactPushedFaceUrl = true,
                previouslyRecorded = false,
            ),
        )
        assertFalse(XiaomiFacePolicy.allowTypeDefault(observedFromCardGetter = false))
    }

    @Test
    fun `previously recorded url is admitted without unlocking type default`() {
        assertTrue(
            XiaomiFacePolicy.isCardCandidate(
                observedFromCardGetter = false,
                exactPushedFaceUrl = false,
                previouslyRecorded = true,
            ),
        )
        assertFalse(XiaomiFacePolicy.allowTypeDefault(observedFromCardGetter = false))
    }
}
