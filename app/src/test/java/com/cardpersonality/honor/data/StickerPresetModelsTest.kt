package com.cardpersonality.honor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StickerPresetModelsTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets/${BuiltinTransitPresets.ASSET_DIR}"),
            File("app/src/main/assets/${BuiltinTransitPresets.ASSET_DIR}"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate transit_logos asset directory from ${File(".").absolutePath}")
    }

    @Test
    fun builtinCatalog_uniqueIds_andEveryRegionPopulated() {
        val all = BuiltinTransitPresets.ALL
        assertTrue("Expected at least 50 real-logo transit presets, got ${all.size}", all.size >= 50)
        assertEquals("Duplicate preset IDs found", all.size, all.map { it.id }.toSet().size)

        TransitRegion.entries.forEach { region ->
            assertTrue(
                "Region ${region.label} has no presets",
                BuiltinTransitPresets.byRegion(region).isNotEmpty(),
            )
        }
    }

    @Test
    fun builtinCatalog_allReferencedOfficialPngsExistOnDisk() {
        val dir = resolveAssetsDir()
        // Verify both official T-Union badge variants exist as valid PNGs
        TUnionBadgeStyle.entries.forEach { style ->
            val f = File(dir, style.assetFile)
            assertTrue("Missing official T-Union PNG: ${f.path}", f.isFile && f.length() > 500L)
        }
        // Verify every preset's brandAsset and secondaryBrandAsset exist as valid PNGs
        BuiltinTransitPresets.ALL.forEach { preset ->
            preset.brandAsset?.let { asset ->
                val f = File(dir, asset)
                assertTrue("Missing brand PNG for ${preset.id}: $asset", f.isFile && f.length() > 200L)
            }
            preset.secondaryBrandAsset?.let { asset ->
                val f = File(dir, asset)
                assertTrue("Missing secondary PNG for ${preset.id}: $asset", f.isFile && f.length() > 200L)
            }
            assertTrue("${preset.id} brandMaxW out of bounds", preset.brandMaxW in 0.08f..0.60f)
            assertTrue("${preset.id} brandMaxH out of bounds", preset.brandMaxH in 0.10f..0.35f)
            assertTrue("${preset.id} tUnionMaxW out of bounds", preset.tUnionMaxW in 0.12f..0.35f)
            assertTrue("${preset.id} tUnionMaxH out of bounds", preset.tUnionMaxH in 0.12f..0.35f)
        }
    }

    @Test
    fun builtinCatalog_searchAndOverridesWork() {
        val bj = BuiltinTransitPresets.ALL.first { it.id == "bj_bmac_white" }
        assertTrue(bj.matchesQuery("北京"))
        assertTrue(bj.matchesQuery("京津冀"))
        assertTrue(bj.matchesQuery("BMAC"))
        assertFalse(bj.matchesQuery("羊城通"))

        assertEquals(TUnionCorner.BOTTOM_RIGHT, bj.resolveTUnionCorner(TUnionCornerOverride.DEFAULT))
        assertEquals(TUnionCorner.TOP_RIGHT, bj.resolveTUnionCorner(TUnionCornerOverride.TOP_RIGHT))
        assertEquals(TUnionCorner.BOTTOM_RIGHT, bj.resolveTUnionCorner(TUnionCornerOverride.BOTTOM_RIGHT))

        assertEquals(TUnionBadgeStyle.BORDERED, bj.resolveTUnionStyle(TUnionBadgeOverride.DEFAULT))
        assertEquals(TUnionBadgeStyle.FRAMELESS, bj.resolveTUnionStyle(TUnionBadgeOverride.FRAMELESS))
        assertEquals(TUnionBadgeStyle.BORDERED, bj.resolveTUnionStyle(TUnionBadgeOverride.BORDERED))

        val hk = BuiltinTransitPresets.ALL.first { it.id == "hk_octopus" }
        assertTrue(hk.matchesQuery("八达通"))
        assertTrue(hk.matchesQuery("octopus"))
    }
}
