package com.example.model

enum class StickerBadgeStyle {
    CORE_VECTOR,
    SOCIAL_BRAND,
    HUD_EMBLEM,
    SCENE_BACKDROP_TILE
}

data class StickerCatalogEntry(
    val id: String,
    val title: String,
    val bnTitle: String,
    val category: StickerCategory,
    val baseKind: AnimatedStickerKind,
    val badgeStyle: StickerBadgeStyle = StickerBadgeStyle.HUD_EMBLEM,
    val emblem: String = "",
    val primaryArgb: Long = 0xFF06B6D4L,
    val accentArgb: Long = 0xFFE11D48L,
    val motion: StickerMotion = baseKind.defaultMotion,
    val sceneBgTheme: String = "",
    val keywords: List<String> = emptyList()
)

internal fun sEntry(
    id: String,
    title: String,
    bnTitle: String,
    category: StickerCategory,
    baseKind: AnimatedStickerKind,
    emblem: String = "",
    primaryArgb: Long = 0xFF06B6D4L,
    accentArgb: Long = 0xFFF59E0BL,
    motion: StickerMotion = baseKind.defaultMotion,
    sceneBgTheme: String = "",
    keywords: List<String> = emptyList()
): StickerCatalogEntry = StickerCatalogEntry(
    id = id,
    title = title,
    bnTitle = bnTitle,
    category = category,
    baseKind = baseKind,
    badgeStyle = if (emblem.isEmpty() && primaryArgb == 0xFF06B6D4L && accentArgb == 0xFFF59E0BL) {
        StickerBadgeStyle.CORE_VECTOR
    } else {
        StickerBadgeStyle.HUD_EMBLEM
    },
    emblem = emblem,
    primaryArgb = primaryArgb,
    accentArgb = accentArgb,
    motion = motion,
    sceneBgTheme = sceneBgTheme,
    keywords = keywords
)

internal fun brandEntry(
    id: String,
    title: String,
    bnTitle: String,
    emblem: String,
    primaryArgb: Long,
    accentArgb: Long = 0xFFFFFFFFL,
    motion: StickerMotion = StickerMotion.PULSE,
    keywords: List<String> = emptyList()
): StickerCatalogEntry = StickerCatalogEntry(
    id = id,
    title = title,
    bnTitle = bnTitle,
    category = StickerCategory.SOCIAL_BRANDS,
    baseKind = AnimatedStickerKind.SUBSCRIBE_CTA,
    badgeStyle = StickerBadgeStyle.SOCIAL_BRAND,
    emblem = emblem,
    primaryArgb = primaryArgb,
    accentArgb = accentArgb,
    motion = motion,
    sceneBgTheme = "BG_SOCIAL_NEON",
    keywords = keywords
)

internal fun bgEntry(
    id: String,
    title: String,
    bnTitle: String,
    baseKind: AnimatedStickerKind,
    themeId: String,
    primaryArgb: Long,
    accentArgb: Long,
    keywords: List<String> = emptyList()
): StickerCatalogEntry = StickerCatalogEntry(
    id = id,
    title = title,
    bnTitle = bnTitle,
    category = StickerCategory.BACKGROUNDS,
    baseKind = baseKind,
    badgeStyle = StickerBadgeStyle.SCENE_BACKDROP_TILE,
    emblem = "BG",
    primaryArgb = primaryArgb,
    accentArgb = accentArgb,
    motion = StickerMotion.FLOAT,
    sceneBgTheme = themeId,
    keywords = keywords
)

/**
 * Unified offline registry of 2,220+ animated newsroom stickers, VFX/doodles, forces/crime,
 * business/tech/water/sky/people/time/ML elements, social logos, and animated scene backgrounds.
 */
object StickerCatalogRegistry {
    val allEntries: List<StickerCatalogEntry> by lazy {
        StickerCatalogPart1.entries +
            StickerCatalogPart2.entries +
            StickerCatalogPart3.entries +
            StickerCatalogPart4.entries +
            StickerCatalogPart5.entries +
            StickerCatalogPart6.entries +
            StickerCatalogPart7.entries +
            StickerCatalogPart8.entries +
            StickerCatalogPart9.entries +
            StickerCatalogPart10.entries +
            StickerCatalogPart11.entries +
            StickerCatalogPart12.entries +
            StickerCatalogPart13.entries +
            StickerCatalogPart14.entries +
            StickerCatalogPart15.entries +
            StickerCatalogPart16.entries +
            StickerCatalogPart17.entries +
            StickerCatalogPart18.entries +
            StickerCatalogPart19.entries +
            StickerCatalogPart20.entries +
            StickerCatalogPart21.entries +
            StickerCatalogPart22.entries +
            StickerCatalogPart23.entries +
            StickerCatalogPart24.entries +
            StickerCatalogPart25.entries +
            StickerCatalogPart26.entries +
            StickerCatalogPart27.entries +
            StickerCatalogPart28.entries +
            StickerCatalogPart29.entries +
            StickerCatalogPart30.entries +
            StickerCatalogPart31.entries
    }

    val searchBlobById: Map<String, String> by lazy {
        allEntries.associate { e ->
            e.id to buildString(96) {
                append(e.title.lowercase())
                append(' ')
                append(e.bnTitle.lowercase())
                append(' ')
                append(e.emblem.lowercase())
                e.keywords.forEach { k ->
                    append(' ')
                    append(k.lowercase())
                }
            }
        }
    }

    private val byIdMap: Map<String, StickerCatalogEntry> by lazy {
        allEntries.associateBy { it.id }
    }

    private val bnNormSuffix = Regex("(গুলোর|গুলি|গুলো|দেরকে|দের|গুলোয়|টিতে|টির|টিকে|য়|তে|কে|ের|র)$")

    internal fun normalizeForIndex(raw: String): String {
        val cleaned = raw.lowercase().trim()
            .replace("য়", "য়")
            .replace("ী", "ি")
            .replace("ূ", "ু")
        val step1 = bnNormSuffix.replace(cleaned, "")
        return if (step1.length >= 4 && step1.endsWith("ে")) {
            step1.dropLast(1)
        } else {
            step1
        }
    }

    /**
     * Inverted keyword -> entries index built lazily once (~0.4MB) for O(1) matching across 1,680+ items.
     */
    val keywordIndex: Map<String, List<StickerCatalogEntry>> by lazy {
        val map = HashMap<String, LinkedHashSet<StickerCatalogEntry>>(4096)
        for (entry in allEntries) {
            if (entry.baseKind == AnimatedStickerKind.DYNAMIC_KEYWORD_CARD ||
                entry.badgeStyle == StickerBadgeStyle.SCENE_BACKDROP_TILE
            ) continue
            for (kw in entry.keywords) {
                val lower = kw.lowercase().trim()
                    .replace("য়", "য়")
                    .replace("ী", "ি")
                    .replace("ূ", "ু")
                if (lower.isNotEmpty()) {
                    map.getOrPut(lower) { LinkedHashSet() }.add(entry)
                    val norm = normalizeForIndex(lower)
                    if (norm.length >= 2 && norm != lower) {
                        map.getOrPut(norm) { LinkedHashSet() }.add(entry)
                    }
                    if (' ' in lower) {
                        for (part in lower.split(' ')) {
                            val p = normalizeForIndex(part)
                            if (p.length >= 3) {
                                map.getOrPut(p) { LinkedHashSet() }.add(entry)
                            }
                        }
                    }
                }
            }
        }
        map.mapValues { it.value.toList() }
    }

    /** Entries with multi-character keywords >= 5 chars for compound-word substring scanning fallback. */
    val compoundFallbackEntries: List<StickerCatalogEntry> by lazy {
        allEntries.filter { entry ->
            entry.baseKind != AnimatedStickerKind.DYNAMIC_KEYWORD_CARD &&
                entry.badgeStyle != StickerBadgeStyle.SCENE_BACKDROP_TILE &&
                entry.keywords.any { it.length >= 5 }
        }
    }

    fun findById(id: String): StickerCatalogEntry? = byIdMap[id]

    fun defaultForKind(kind: AnimatedStickerKind): StickerCatalogEntry {
        return allEntries.firstOrNull { it.baseKind == kind }
            ?: StickerCatalogEntry(
                id = "kind_${kind.name.lowercase()}",
                title = kind.title,
                bnTitle = kind.bnTitle,
                category = kind.category,
                baseKind = kind,
                badgeStyle = StickerBadgeStyle.CORE_VECTOR,
                keywords = kind.keywords
            )
    }
}
