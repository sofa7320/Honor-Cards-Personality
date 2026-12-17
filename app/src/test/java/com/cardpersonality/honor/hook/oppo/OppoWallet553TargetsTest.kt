package com.cardpersonality.honor.hook.oppo

import com.cardpersonality.honor.hook.xiaomi.DexClassIndex
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Desktop (JVM) verification of the OPPO engine's hook targets against the **real shipped
 * 欧加钱包 5.53.0 APK** (no OPPO device is available, same policy as the Xiaomi tests).
 *
 * What broke in the field (PLQ110 diagnostic 2026-12-15): the engine still looked for
 * `com.nearme.pay.domain.rsp.PayCardInfo`, `com.nearme.wallet.entrance.bean.EntranceCard`,
 * `com.nearme.iccoa.net.VerifyIssuerCardRsp`, `com.nearme.wallet.nfc.bus.net.BackupCard` and
 * `com.nearme.wallet.db.*Dao_Impl` — all moved since 5.52.0. These tests pin the new locations
 * (and the absence of the old ones, which is why [MODEL_CLASS_ALIASES] exists) so a future
 * wallet update that moves them again fails here instead of silently on device.
 *
 * Method-level facts verified separately with dexdump (see work/re/oppo/OPPO-5.53.0-ADAPTATION.md):
 *  - consume-page loader `f1(String,int,boolean)` (5.52) is `i1(String,int,boolean)` in 5.53;
 *  - `CardCoverSettingUtil$Companion.loadBitmapSync` grew to (Context,String,int,int);
 *  - Room entities are obfuscated public-field beans (d60.x/d60.w/d60.o), no getters.
 * DexClassIndex parses class_defs only, so method shapes are not asserted here.
 */
class OppoWallet553TargetsTest {

    private companion object {
        val index: DexClassIndex? by lazy {
            locateApk()?.let { DexClassIndex.fromFiles(listOf(it)) }
        }

        private fun locateApk(): File? {
            val override = System.getProperty("oppo.apk") ?: System.getenv("OPPO_APK")
            if (!override.isNullOrBlank()) return File(override).takeIf { it.isFile }
            var dir: File? = File("").absoluteFile
            var depth = 0
            while (dir != null && depth < 6) {
                val candidate = File(dir, "多端适配/欧加钱包_5.53.0.apk")
                if (candidate.isFile) return candidate
                dir = dir.parentFile
                depth++
            }
            return null
        }
    }

    private fun requireIndex(): DexClassIndex {
        assumeTrue("欧加钱包_5.53.0.apk not present; skipping shipped-APK target test", index != null)
        return index!!
    }

    @Test
    fun `model getter classes exist at the 5_53 locations`() {
        val idx = requireIndex()
        assertTrue("class count too small: ${idx.classCount}", idx.classCount >= 30000)
        for (name in listOf(
            "com.nearme.wallet.db.NfcCard",
            "com.nearme.wallet.db.NfcCardDetail",
            "com.nearme.nfc.domain.transit.rsp.CardDetailRsp",
            "com.nearme.pay.domain.rsp.CardDetailRspVo",
            "com.nearme.common.domain.rsp.PayCardInfo",
            "com.nearme.pay.domain.rsp.PayCardInfoExtra",
            "com.finshell.wallet.supercard.net.rsp.CardInfo",
            "com.nearme.wallet.db.CarInfo",
            "com.nearme.nfc.domain.door.rsp.CardTheme",
            "com.nearme.wallet.db.EntranceCard",
            "com.finshell.wallet.iccoa.net.VerifyIssuerCardRsp",
            "com.finshell.wallet.nfc.bus.net.BackupCard",
        )) {
            assertNotNull("5.53.0 missing model class $name", idx.byName(name))
        }
    }

    @Test
    fun `PayCardInfoExtra overrides the moved PayCardInfo`() {
        val idx = requireIndex()
        val extra = idx.byName("com.nearme.pay.domain.rsp.PayCardInfoExtra")
        assertNotNull(extra)
        assertEquals(
            "Lcom/nearme/common/domain/rsp/PayCardInfo;",
            extra!!.superDescriptor,
        )
    }

    @Test
    fun `legacy model locations are absent so aliases are required`() {
        val idx = requireIndex()
        for (name in listOf(
            "com.nearme.pay.domain.rsp.PayCardInfo",
            "com.nearme.wallet.entrance.bean.EntranceCard",
            "com.nearme.iccoa.net.VerifyIssuerCardRsp",
            "com.nearme.wallet.nfc.bus.net.BackupCard",
        )) {
            assertNull("legacy location unexpectedly present: $name", idx.byName(name))
        }
    }

    @Test
    fun `room dao impls and widget classes exist at the 5_53 locations`() {
        val idx = requireIndex()
        for (name in listOf(
            "com.nearme.wallet.room.dao.NfcCardRoomDao_Impl",
            "com.nearme.wallet.room.dao.NfcCardDetailRoomDao_Impl",
            "com.nearme.wallet.room.dao.EntranceCardRoomDao_Impl",
            "com.finshell.finui.widget.imageview.CircleNetworkImageView",
            "com.finshell.finui.utils.CardCoverSettingUtil",
            "com.finshell.finui.widget.atomic.FinBigCardFaceView",
            "com.finshell.finui.widget.atomic.card.FinCustomCardView",
            "com.finshell.finui.widget.atomic.FinSmallCardFaceView",
            "com.finshell.finui.widget.atomic.card.FinUINfcCardFaceView",
        )) {
            assertNotNull("5.53.0 missing hook target $name", idx.byName(name))
        }
        assertNull(
            "legacy DAO location unexpectedly present",
            idx.byName("com.nearme.wallet.db.NfcCardRoomDao_Impl"),
        )
    }

    @Test
    fun `r18 door authority join and ebike routing classes exist`() {
        val idx = requireIndex()
        for (name in listOf(
            // EntranceCard carries cardName/localImgPath/localImgSelPath (field-read join source).
            "com.nearme.wallet.db.EntranceCard",
            // Wallet's own family routing: cardType 21 -> EBikeCardPage, 6 -> DoorCardPage.
            "com.nearme.pay.business.consume.card.NfcCardPageFactory",
            "com.nearme.pay.business.consume.card.ebike.EBikeCardPage",
            "com.nearme.pay.business.consume.card.door.DoorCardPage",
            "com.nearme.pay.business.consume.card.carkey.CarKeyCardPage",
            "com.nearme.pay.business.consume.card.school.SchoolCardPage",
            // Bag-list display bean (title/bg/classType) built from NfcCard by wf/c.j.
            "com.nearme.wallet.room.bean.QuickCardPkgItemBean",
        )) {
            assertNotNull("5.53.0 missing r18 target $name", idx.byName(name))
        }
    }
}
