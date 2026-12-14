package com.cardpersonality.honor.data

import org.json.JSONArray
import org.json.JSONObject

/** Geographic regions for grouping built-in China T-Union transit card sticker presets. */
enum class TransitRegion(val id: String, val label: String) {
    GENERIC("generic", "通用"),
    MUNICIPALITY("municipality", "直辖市"),
    SOUTH("south", "华南"),
    EAST("east", "华东"),
    CENTRAL("central", "华中"),
    NORTHEAST("northeast", "东北"),
    SOUTHWEST("southwest", "西南"),
    NORTHWEST("northwest", "西北"),
    HONGKONG_MACAU("hkmacau", "港澳"),
}

/** Placement corner for the China T-Union ("交通联合") logo sticker. */
enum class TUnionCorner(val label: String) {
    TOP_RIGHT("右上角"),
    BOTTOM_RIGHT("右下角"),
    TOP_LEFT("左上角"),
    BOTTOM_LEFT("左下角"),
}

/** Optional user override in the preset picker to move the T-Union badge away from artwork. */
enum class TUnionCornerOverride(val label: String) {
    DEFAULT("版面默认"),
    TOP_RIGHT("交联右上"),
    BOTTOM_RIGHT("交联右下"),
}

/** Authentic bundled China T-Union ("交通联合") official logo PNG variants in `assets/transit_logos/`. */
enum class TUnionBadgeStyle(val assetFile: String, val label: String) {
    FRAMELESS("t_union_official.png", "无边彩标"),
    BORDERED("t_union_bordered.png", "白边彩标"),
}

/** Optional user override for the China T-Union badge variant in the preset picker. */
enum class TUnionBadgeOverride(val label: String) {
    DEFAULT("默认"),
    FRAMELESS("无边标"),
    BORDERED("白边标"),
}

/**
 * Built-in China T-Union transit card sticker-only layout preset backed by real official logo PNGs
 * bundled in `assets/transit_logos/` (never touches the card background).
 * Applying a preset materializes independent, fully editable [StickerSpec] layers.
 */
data class BuiltinTransitPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val region: TransitRegion,
    /** Exact filename in `assets/transit_logos/`, or null for T-Union-only / editable-text templates. */
    val brandAsset: String? = null,
    /** Optional second real logo asset (e.g. bottom-left co-brand like 岭南通·羊城通). */
    val secondaryBrandAsset: String? = null,
    val brandLabel: String = "",
    /** Max normalized width & height bounding box for the primary brand logo (preserving exact PNG aspect). */
    val brandMaxW: Float = 0.42f,
    val brandMaxH: Float = 0.21f,
    /** Optional editable text sticker placed beside an emblem-only logo (or standalone for custom city). */
    val companionText: String? = null,
    val defaultTUnionCorner: TUnionCorner = TUnionCorner.TOP_RIGHT,
    val defaultTUnionStyle: TUnionBadgeStyle = TUnionBadgeStyle.FRAMELESS,
    val tUnionMaxW: Float = 0.23f,
    val tUnionMaxH: Float = 0.22f,
) {
    fun resolveTUnionCorner(override: TUnionCornerOverride): TUnionCorner = when (override) {
        TUnionCornerOverride.DEFAULT -> defaultTUnionCorner
        TUnionCornerOverride.TOP_RIGHT -> TUnionCorner.TOP_RIGHT
        TUnionCornerOverride.BOTTOM_RIGHT -> TUnionCorner.BOTTOM_RIGHT
    }

    fun resolveTUnionStyle(override: TUnionBadgeOverride): TUnionBadgeStyle = when (override) {
        TUnionBadgeOverride.DEFAULT -> defaultTUnionStyle
        TUnionBadgeOverride.FRAMELESS -> TUnionBadgeStyle.FRAMELESS
        TUnionBadgeOverride.BORDERED -> TUnionBadgeStyle.BORDERED
    }

    fun matchesQuery(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return title.lowercase().contains(q) ||
            subtitle.lowercase().contains(q) ||
            brandLabel.lowercase().contains(q) ||
            (companionText?.lowercase()?.contains(q) == true) ||
            keywords.lowercase().contains(q) ||
            region.label.lowercase().contains(q)
    }
}

/**
 * User-saved or imported sticker layout preset (stickers + coordinates/styles ONLY, no background).
 */
data class UserStickerPreset(
    val id: String,
    val name: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val stickers: List<StickerSpec> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("formatVersion", FORMAT_VERSION)
        put("id", id)
        put("name", name)
        put("note", note)
        put("createdAt", createdAt)
        val arr = JSONArray()
        stickers.forEach { arr.put(it.toJson()) }
        put("stickers", arr)
    }

    companion object {
        const val FORMAT_VERSION = 1

        fun fromJson(o: JSONObject): UserStickerPreset {
            val list = ArrayList<StickerSpec>()
            val arr = o.optJSONArray("stickers")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    list.add(StickerSpec.fromJson(item))
                }
            }
            val rawName = o.optString("name", "").trim().ifBlank { "未命名贴纸预设" }
            val rawId = o.optString("id", "").trim().ifBlank { "up_" + System.nanoTime() }
            return UserStickerPreset(
                id = rawId,
                name = rawName,
                note = o.optString("note", "").trim(),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                stickers = list,
            )
        }
    }
}
