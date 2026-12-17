package com.example.engine

import com.example.model.AnimatedStickerItem
import com.example.model.AnimatedStickerKind
import com.example.model.AutoContentStyle
import com.example.model.AutoSfxKind
import com.example.model.ClipType
import com.example.model.MediaClip
import com.example.model.MotionCardStyle
import com.example.model.NewsFilter
import com.example.model.NewsProject
import com.example.model.NewsTransition
import com.example.model.OverlayStyle
import com.example.model.PhotoMotionPreset
import com.example.model.StickerCatalogEntry
import com.example.model.StickerCatalogRegistry
import com.example.model.StickerCategory
import com.example.model.SubtitleAnimation
import com.example.model.SubtitleCue
import com.example.model.SubtitlePresetStyle
import com.example.model.TextOverlayItem
import java.util.UUID

data class GeneratedStoryboardResult(
    val sceneClips: List<MediaClip>,
    val stickers: List<AnimatedStickerItem>,
    val cues: List<SubtitleCue>,
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val detectedStyle: AutoContentStyle = AutoContentStyle.BREAKING_NEWS,
    val recommendedSubPreset: SubtitlePresetStyle = SubtitlePresetStyle.DOC_WORD_BOX,
    val recommendedSubAnim: SubtitleAnimation = SubtitleAnimation.WORD_HIGHLIGHT
)

private data class VisualBeat(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val parentCueText: String
)

/**
 * 100% Offline Audio/SRT/Script -> Rapid Motion Graphics Photo-Card & Scene Engine.
 * - Slices any cue >3.05s into crisp ~1.75s audio-synced visual beats so no visual lingers too long.
 * - Enforces strict anti-repetition across sticker IDs (24-beat window), sticker kinds (10-beat window + usage decay),
 *   contextual scene backdrops (10-beat window), camera motions, transitions, and Motion Graphics Photo Card styles.
 */
object OfflineStoryboardEngine {

    private val rangeRegex = Regex("""^\s*\[?(\d{1,2}):(\d{2})\]?\s*[-–—>]+\s*\[?(\d{1,2}):(\d{2})\]?\s*[:\-]?\s*(.+)$""")
    private val singleStampRegex = Regex("""^\s*\[?(\d{1,2}):(\d{2})\]?\s*[:\-]?\s*(.+)$""")

    private val stopWords = setOf(
        "এবং", "কিন্তু", "তবে", "আর", "ও", "বা", "যে", "যা", "যদি", "তাহলে", "কারণ", "জন্য", "জন্যে",
        "থেকে", "হতে", "দিয়ে", "নিয়ে", "সাথে", "সঙ্গে", "করে", "করা", "হয়েছে", "হবে", "হয়", "হচ্ছে",
        "করছে", "করেন", "বলেন", "বলেছেন", "জানান", "জানিয়েছেন", "জানা", "গেছে", "যায়", "পারে",
        "এই", "সেই", "ওই", "এক", "একটি", "কোনো", "কোন", "সব", "সকল", "অনেক", "কিছু", "বেশি", "কম",
        "আজ", "গত", "আগামী", "নতুন", "বড়", "ছোট", "ভালো", "খারাপ", "মধ্যে", "উপর", "নিচে", "পাশে",
        "তার", "তাদের", "তাঁর", "তাঁদের", "আমরা", "আমাদের", "আপনার", "তারা", "তিনি", "এখন", "তখন",
        "আবার", "আরও", "শুধু", "না", "নয়", "নেই", "ছিল", "ছিলেন", "থাকে", "থাকবে", "দেওয়া", "নেওয়া",
        "মতো", "হিসেবে", "দিকে", "সময়", "এমন", "করাই", "হলে", "হন", "রয়েছে", "রয়েছেন", "চলছে",
        "the", "and", "for", "with", "that", "this", "from", "into", "about", "after", "before",
        "over", "under", "been", "have", "has", "had", "were", "was", "are", "is", "will", "would",
        "could", "should", "they", "their", "them", "there", "here", "what", "when", "where", "which",
        "today", "yesterday", "said", "says", "news", "report", "update", "more", "some", "many"
    )

    private fun normalizeToken(token: String): String = StickerCatalogRegistry.normalizeForIndex(token)

    private val negationTokens = setOf(
        "না", "নয়", "নয়", "নেই", "যায়নি", "যায়নি", "হয়নি", "হয়নি", "মেলেনি",
        "বন্ধ", "নাকচ", "বাতিল", "অজ্ঞাত", "নিখোঁজ",
        "not", "no", "never", "deny", "denied", "cannot", "can't", "failed", "unknown"
    )
    private val negationPhrases = listOf(
        "জানা যায়নি", "জানা যায়নি", "পাওয়া যায়নি", "পাওয়া যায়নি",
        "খুঁজে পাওয়া যায়নি", "গ্রেপ্তার হয়নি", "শনাক্ত হয়নি", "পরিচয় মেলেনি"
    )

    private val roastSignals = listOf(
        "রোস্ট", "রোস্টিং", "ভণ্ডামি", "ভাওতাবাজি", "চাপাবাজি", "ধাপ্পাবাজি", "মিথ্যাচার", "ভুয়া দাবি",
        "কটাক্ষ", "ব্যঙ্গ", "এক্সপোজ", "খোঁচা", "পচানো", "নাটকীয়তা", "মুখোশ উন্মোচন",
        "roast", "roasting", "satire", "expose", "hypocrisy", "clown", "sarcasm", "cap", "bluff", "troll", "savage"
    )
    private val funnySignals = listOf(
        "ফানি", "হাসি", "হাহা", "কমেডি", "মজা", "মজার", "কৌতুক", "মিম", "প্র্যাঙ্ক", "রসিকতা", "শকড", "ভ্যাবাচ্যাকা",
        "funny", "comedy", "laugh", "haha", "lol", "meme", "joke", "prank", "hilarious", "cringe", "bruh", "wtf"
    )
    private val informativeSignals = listOf(
        "জানেন কি", "অজানা তথ্য", "বিজ্ঞান", "গবেষণা", "ইতিহাস", "পরিসংখ্যান", "ধাপে ধাপে", "টিপস", "কিভাবে",
        "বৈশিষ্ট্য", "কৌশল", "প্রযুক্তি", "মগজ", "আইকিউ", "অবাক তথ্য", "ওয়েবসাইট", "চেকলিস্ট",
        "fact", "science", "history", "research", "stats", "tips", "guide", "tutorial", "how to", "explain", "200 iq", "brain"
    )
    private val documentarySignals = listOf(
        "সীমান্ত", "আর্কাইভ", "মরদেহ", "নিহত", "অতর্কিত", "তদন্ত", "বিচার", "ন্যায়বিচার", "রাডার", "সেনাবাহিনী",
        "নৌবাহিনী", "কূটনীতি", "মামলা", "বিজিবি", "মুক্তিযুদ্ধ", "শহীদ", "গোলাগুলি", "রাষ্ট্রীয় মর্যাদা",
        "documentary", "archive", "border", "investigation", "verdict", "geopolitics", "chronicle", "tragedy"
    )

    fun detectContentStyle(text: String): AutoContentStyle {
        val lower = text.lowercase()
        val roastHits = roastSignals.count { lower.contains(it) }
        val funnyHits = funnySignals.count { lower.contains(it) }
        val infoHits = informativeSignals.count { lower.contains(it) }
        val docHits = documentarySignals.count { lower.contains(it) }

        val topScore = maxOf(roastHits, funnyHits, infoHits, docHits)
        if (topScore == 0) return AutoContentStyle.BREAKING_NEWS

        return when {
            roastHits == topScore -> AutoContentStyle.ROASTING_NEWS
            funnyHits == topScore -> AutoContentStyle.FUNNY_MEME
            infoHits == topScore -> AutoContentStyle.INFORMATIVE
            docHits == topScore -> AutoContentStyle.DOCUMENTARY
            else -> AutoContentStyle.BREAKING_NEWS
        }
    }

    fun detectNegation(text: String): Boolean {
        val lower = text.lowercase()
        if (negationPhrases.any { lower.contains(it) }) return true
        val tokens = lower.split(Regex("""[\s,।.!?;:'"()\[\]{}\-–—/]+"""))
        return tokens.any { it in negationTokens }
    }

    fun extractCalloutBadge(text: String, fallback: String): String {
        val words = text.trim()
            .split(Regex("""[\s,।.!?;:'"()\[\]{}\-–—/]+"""))
            .map { it.trim() }
            .filter { w ->
                val l = w.lowercase()
                w.length >= 2 && l !in stopWords && !l.all { it.isDigit() }
            }
        if (words.isEmpty()) return fallback.take(22)
        val picked = words.take(3).joinToString(" ")
        return if (picked.length > 24) words.take(2).joinToString(" ").take(24) else picked
    }

    /**
     * Public helper kept for direct sentence queries & tests.
     */
    fun matchVisualForSentence(text: String): List<Pair<AnimatedStickerKind, String>> {
        val picks = matchCatalogForBeat(
            text = text,
            recentIds = emptySet(),
            recentKinds = emptySet(),
            lastPrimaryKind = null,
            kindUsageCounts = emptyMap(),
            lastCategory = null
        )
        if (picks.isNotEmpty()) {
            return picks.map { entry ->
                if (entry.baseKind == AnimatedStickerKind.DYNAMIC_KEYWORD_CARD) {
                    entry.baseKind to extractFocusKeyword(text)
                } else {
                    entry.baseKind to entry.bnTitle
                }
            }
        }
        val focus = extractFocusKeyword(text)
        return listOf(AnimatedStickerKind.DYNAMIC_KEYWORD_CARD to focus.ifBlank { "BREAKING" })
    }

    fun matchStickersForText(text: String): List<AnimatedStickerKind> {
        return matchVisualForSentence(text).map { it.first }
    }

    private fun matchCatalogForBeat(
        text: String,
        recentIds: Collection<String>,
        recentKinds: Collection<AnimatedStickerKind>,
        lastPrimaryKind: AnimatedStickerKind?,
        kindUsageCounts: Map<AnimatedStickerKind, Int>,
        lastCategory: StickerCategory?
    ): List<StickerCatalogEntry> {
        val rawLower = text.lowercase()
            .replace("য়", "য়")
            .replace("ী", "ি")
            .replace("ূ", "ু")

        val tokens = rawLower
            .split(Regex("""[\s,।.!?;:'"()\[\]{}\-–—/]+"""))
            .filter { it.isNotBlank() }
        val stemmedTokens = tokens.map { normalizeToken(it) }.filter { it.length >= 2 }
        if (stemmedTokens.isEmpty()) return emptyList()

        val index = StickerCatalogRegistry.keywordIndex
        val hitScores = HashMap<StickerCatalogEntry, Int>(64)

        for (rawTok in tokens) {
            val normTok = normalizeToken(rawTok)
            if (normTok.length < 2) continue

            val matchedSet = HashSet<StickerCatalogEntry>()
            index[rawTok]?.let { matchedSet.addAll(it) }
            if (normTok != rawTok) {
                index[normTok]?.let { matchedSet.addAll(it) }
            }
            for (entry in matchedSet) {
                val isPrimary = entry.keywords.any { kw ->
                    val lk = kw.lowercase().replace("য়", "য়").replace("ী", "ি").replace("ূ", "ু")
                    lk == rawTok || normalizeToken(lk) == normTok
                }
                hitScores[entry] = (hitScores[entry] ?: 0) + if (isPrimary) 6 else 2
            }
        }

        // Fast compound-word substring check only when direct index hits are sparse
        if (hitScores.size < 6) {
            for (entry in StickerCatalogRegistry.compoundFallbackEntries) {
                var subScore = 0
                for (kw in entry.keywords) {
                    val lowerKw = kw.lowercase()
                        .replace("য়", "য়")
                        .replace("ী", "ি")
                        .replace("ূ", "ু")
                    if (lowerKw.length >= 5 && rawLower.contains(lowerKw)) {
                        subScore += 3
                    } else {
                        val normKw = normalizeToken(lowerKw)
                        if (normKw.length >= 4 && stemmedTokens.any { it.startsWith(normKw) }) {
                            subScore += 2
                        }
                    }
                }
                if (subScore > 0) {
                    hitScores[entry] = (hitScores[entry] ?: 0) + subScore
                }
            }
        }

        if (hitScores.isEmpty()) return emptyList()

        val hasNonRepeatingKind = lastPrimaryKind != null && hitScores.entries.any { (e, hits) ->
            hits >= 2 && e.baseKind != lastPrimaryKind && e.id !in recentIds
        }

        val scored = hitScores.entries
            .map { (entry, rawHits) ->
                var adjusted = rawHits
                if (!entry.id.contains("_x_")) adjusted += 2
                if (entry.id in recentIds) adjusted -= 60
                if (entry.baseKind == lastPrimaryKind) {
                    adjusted -= if (hasNonRepeatingKind) 120 else 35
                }
                if (entry.baseKind in recentKinds) adjusted -= 26
                adjusted -= (kindUsageCounts[entry.baseKind] ?: 0) * 9
                if (lastCategory != null && entry.category == lastCategory) adjusted -= 4
                Triple(entry, rawHits, adjusted)
            }
            .sortedWith(
                compareByDescending<Triple<StickerCatalogEntry, Int, Int>> { it.third }
                    .thenByDescending { it.second }
                    .thenBy { it.first.id }
            )

        val first = scored.first().first
        // Pick a second distinct visual from a different baseKind only occasionally when fresh
        val second = scored.drop(1)
            .firstOrNull { (cand, rawHits, _) ->
                rawHits >= 4 &&
                    cand.baseKind != first.baseKind &&
                    cand.baseKind != lastPrimaryKind &&
                    cand.id != first.id &&
                    cand.id !in recentIds
            }?.first

        return if (second != null) listOf(first, second) else listOf(first)
    }

    fun extractFocusKeyword(text: String): String {
        val words = text.trim()
            .split(Regex("""[\s,।.!?;:'"()\[\]{}\-–—/]+"""))
            .map { it.trim() }
            .filter { word ->
                val lower = word.lowercase()
                word.length >= 3 && lower !in stopWords && !lower.all { ch -> ch.isDigit() }
            }

        if (words.isEmpty()) return text.trim().take(18)

        val bestSingle = words.maxByOrNull { it.length } ?: words.first()
        val bestIdx = words.indexOf(bestSingle)
        val nextWord = words.getOrNull(bestIdx + 1)
        val combined = if (nextWord != null && (bestSingle.length + nextWord.length + 1) <= 20) {
            "$bestSingle $nextWord"
        } else {
            bestSingle
        }
        return combined.take(22)
    }

    fun buildCuesFromProject(project: NewsProject): List<SubtitleCue> {
        if (project.subtitles.cues.isNotEmpty()) {
            return project.subtitles.cues
        }

        val rawScript = project.scriptText.trim().ifBlank {
            "${project.headlineText}. ${project.subHeadlineText}"
        }
        val audioDur = project.audio.voiceoverDurationMs.takeIf { it > 1500L }
            ?: project.totalDurationMs.takeIf { it > 1500L }
            ?: 0L

        return parseScriptToTimedCues(rawScript, audioDur)
    }

    fun parseScriptToTimedCues(rawScript: String, totalAudioMs: Long = 0L): List<SubtitleCue> {
        val trimmed = rawScript.trim()
        if (trimmed.isEmpty()) return emptyList()

        if (trimmed.contains("-->")) {
            val srtCues = SrtParser.parse(trimmed)
            if (srtCues.isNotEmpty()) return srtCues
        }

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val explicitCues = mutableListOf<SubtitleCue>()
        var foundTimestamps = false

        for (i in lines.indices) {
            val line = lines[i]
            val rangeM = rangeRegex.find(line)
            if (rangeM != null) {
                foundTimestamps = true
                val startMs = (rangeM.groupValues[1].toLong() * 60L + rangeM.groupValues[2].toLong()) * 1000L
                val endMs = ((rangeM.groupValues[3].toLong() * 60L + rangeM.groupValues[4].toLong()) * 1000L)
                    .coerceAtLeast(startMs + 1200L)
                val body = rangeM.groupValues[5].trim()
                if (body.isNotEmpty()) {
                    explicitCues.add(
                        SubtitleCue(index = explicitCues.size + 1, startMs = startMs, endMs = endMs, text = body)
                    )
                }
                continue
            }

            val singleM = singleStampRegex.find(line)
            if (singleM != null) {
                foundTimestamps = true
                val startMs = (singleM.groupValues[1].toLong() * 60L + singleM.groupValues[2].toLong()) * 1000L
                val body = singleM.groupValues[3].trim()
                if (body.isNotEmpty()) {
                    explicitCues.add(
                        SubtitleCue(index = explicitCues.size + 1, startMs = startMs, endMs = startMs + 2800L, text = body)
                    )
                }
            }
        }

        if (foundTimestamps && explicitCues.isNotEmpty()) {
            val sorted = explicitCues.sortedBy { it.startMs }.toMutableList()
            for (i in 0 until sorted.lastIndex) {
                val cur = sorted[i]
                val nextStart = sorted[i + 1].startMs
                if (cur.endMs > nextStart || cur.endMs == cur.startMs + 2800L) {
                    sorted[i] = cur.copy(endMs = nextStart.coerceAtLeast(cur.startMs + 900L))
                }
            }
            if (totalAudioMs > sorted.last().startMs + 1000L) {
                val last = sorted.last()
                sorted[sorted.lastIndex] = last.copy(endMs = totalAudioMs)
            }
            return sorted
        }

        val sentences = trimmed.split(Regex("""[।.!?\n]+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (sentences.isEmpty()) return emptyList()

        val targetTotal = if (totalAudioMs >= sentences.size * 1200L) {
            totalAudioMs
        } else {
            sentences.size * 3000L
        }
        val totalChars = sentences.sumOf { it.length.coerceAtLeast(6) }.toDouble()
        var cursorMs = 0L

        return sentences.mapIndexed { idx, sentence ->
            val weight = sentence.length.coerceAtLeast(6) / totalChars
            val dur = if (idx == sentences.lastIndex) {
                (targetTotal - cursorMs).coerceAtLeast(1200L)
            } else {
                (targetTotal * weight).toLong().coerceAtLeast(1300L)
            }
            val cue = SubtitleCue(
                index = idx + 1,
                startMs = cursorMs,
                endMs = cursorMs + dur,
                text = sentence
            )
            cursorMs += dur
            cue
        }
    }

    /**
     * Slices any cue >3.05s into crisp ~1.75s visual sub-beats so motion-graphic cards and
     * animated backgrounds switch dynamically with narration and never feel static or repetitive!
     */
    private fun subdivideCueIntoVisualBeats(cue: SubtitleCue, targetBeatMs: Long = 1750L): List<VisualBeat> {
        val dur = (cue.endMs - cue.startMs).coerceAtLeast(1000L)
        val cleanText = cue.text.replace('\n', ' ').trim()
        val words = cleanText.split(Regex("""\s+""")).filter { it.isNotBlank() }

        if (dur <= (targetBeatMs * 1.72f).toLong() || words.size < 2) {
            return listOf(VisualBeat(cue.startMs, cue.endMs, cleanText, cleanText))
        }

        val beatCount = ((dur + 550L) / targetBeatMs).toInt().coerceIn(2, 12).coerceAtMost(words.size)
        val beats = mutableListOf<VisualBeat>()
        val perBeatDur = dur / beatCount

        for (b in 0 until beatCount) {
            val wStart = (words.size * b) / beatCount
            val wEnd = if (b == beatCount - 1) words.size else (words.size * (b + 1)) / beatCount
            val sliceText = words.subList(wStart, wEnd).joinToString(" ").ifBlank { cleanText }
            val bStart = cue.startMs + b * perBeatDur
            val bEnd = if (b == beatCount - 1) cue.endMs else cue.startMs + (b + 1) * perBeatDur
            beats.add(VisualBeat(bStart, bEnd, sliceText, cleanText))
        }
        return beats
    }

    fun generateStoryboard(
        cues: List<SubtitleCue>,
        transitionCycle: List<NewsTransition>,
        documentaryMode: Boolean = false,
        contentStyle: AutoContentStyle = AutoContentStyle.AUTO_DETECT
    ): GeneratedStoryboardResult {
        if (cues.isEmpty()) {
            return GeneratedStoryboardResult(emptyList(), emptyList(), emptyList())
        }

        val fullScript = cues.joinToString(" ") { it.text }
        val resolvedStyle = when {
            contentStyle != AutoContentStyle.AUTO_DETECT -> contentStyle
            documentaryMode -> AutoContentStyle.DOCUMENTARY
            else -> detectContentStyle(fullScript)
        }

        val targetBeatMs = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS, AutoContentStyle.FUNNY_MEME -> 1400L
            AutoContentStyle.INFORMATIVE -> 1600L
            AutoContentStyle.DOCUMENTARY, AutoContentStyle.BREAKING_NEWS, AutoContentStyle.AUTO_DETECT -> 1750L
        }

        val beats = cues.flatMap { subdivideCueIntoVisualBeats(it, targetBeatMs) }
        val clips = mutableListOf<MediaClip>()
        val stickers = mutableListOf<AnimatedStickerItem>()
        val overlays = mutableListOf<TextOverlayItem>()

        val motionCycle = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS, AutoContentStyle.FUNNY_MEME -> listOf(
                PhotoMotionPreset.POP_PUNCH,
                PhotoMotionPreset.FLASH_PULSE,
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.HEARTBEAT,
                PhotoMotionPreset.TILT_DRIFT
            )
            AutoContentStyle.INFORMATIVE -> listOf(
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.DIAG_SWEEP,
                PhotoMotionPreset.PAN_RIGHT,
                PhotoMotionPreset.ZOOM_OUT,
                PhotoMotionPreset.PAN_LEFT
            )
            else -> listOf(
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.DIAG_SWEEP,
                PhotoMotionPreset.POP_PUNCH,
                PhotoMotionPreset.ZOOM_OUT,
                PhotoMotionPreset.PAN_RIGHT,
                PhotoMotionPreset.PAN_LEFT,
                PhotoMotionPreset.TILT_DRIFT
            )
        }

        val effectiveTransitions = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS, AutoContentStyle.FUNNY_MEME ->
                listOf(NewsTransition.ZOOM_CUT, NewsTransition.GLITCH_SCAN, NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT)
            AutoContentStyle.INFORMATIVE ->
                listOf(NewsTransition.SLIDE_LEFT, NewsTransition.WIPE_BAR, NewsTransition.ZOOM_CUT, NewsTransition.CROSSFADE)
            AutoContentStyle.DOCUMENTARY ->
                listOf(NewsTransition.CROSSFADE, NewsTransition.DIP_BLACK, NewsTransition.WIPE_BAR, NewsTransition.SLIDE_RIGHT)
            else -> if (transitionCycle.isNotEmpty()) {
                transitionCycle
            } else {
                listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT, NewsTransition.ZOOM_CUT, NewsTransition.WIPE_BAR)
            }
        }

        val cardStyleCycle = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS -> listOf(
                MotionCardStyle.ROAST_MEME_CARD,
                MotionCardStyle.COMIC_POP_CARD,
                MotionCardStyle.EDITORIAL_FRAME,
                MotionCardStyle.SPLIT_SPOTLIGHT_CARD,
                MotionCardStyle.NEON_GLASS_HOLO
            )
            AutoContentStyle.FUNNY_MEME -> listOf(
                MotionCardStyle.COMIC_POP_CARD,
                MotionCardStyle.ROAST_MEME_CARD,
                MotionCardStyle.CYBER_KINETIC_CARD,
                MotionCardStyle.NEON_GLASS_HOLO,
                MotionCardStyle.GLASS_PHOTO_CARD
            )
            AutoContentStyle.INFORMATIVE -> listOf(
                MotionCardStyle.CYBER_KINETIC_CARD,
                MotionCardStyle.NEON_GLASS_HOLO,
                MotionCardStyle.GLASS_PHOTO_CARD,
                MotionCardStyle.SPLIT_SPOTLIGHT_CARD,
                MotionCardStyle.DOC_CHRONICLE_CARD
            )
            AutoContentStyle.DOCUMENTARY -> listOf(
                MotionCardStyle.DOC_CHRONICLE_CARD,
                MotionCardStyle.LUXURY_GOLD_CARD,
                MotionCardStyle.TACTICAL_HUD_CARD,
                MotionCardStyle.EDITORIAL_FRAME,
                MotionCardStyle.GLASS_PHOTO_CARD
            )
            else -> listOf(
                MotionCardStyle.GLASS_PHOTO_CARD,
                MotionCardStyle.LUXURY_GOLD_CARD,
                MotionCardStyle.NEON_GLASS_HOLO,
                MotionCardStyle.EDITORIAL_FRAME,
                MotionCardStyle.SPLIT_SPOTLIGHT_CARD,
                MotionCardStyle.TACTICAL_HUD_CARD
            )
        }

        val roastBgPool = listOf(
            "BG_ROAST_FIRE_DARK", "BG_PODCAST_STUDIO_NEON", "BG_CINEMA_NOIR_SPOTLIGHT",
            "BG_NEWS_CLIPPING_DARK", "BG_GLITCH_VHS", "BG_MEME_NEON_GRID", "BG_COMIC_BURST",
            "BG_BREAKING_RED", "BG_FUNNY_COMIC_POP", "BG_KINETIC_STRIPES_2D", "BG_DUOTONE_STUDIO_2D"
        )
        val funnyBgPool = listOf(
            "BG_FUNNY_COMIC_POP", "BG_PODCAST_STUDIO_NEON", "BG_MEME_NEON_GRID", "BG_CELEBRATION_PARTY",
            "BG_SOCIAL_NEON", "BG_COMIC_BURST", "BG_COSMOS_NEBULA", "BG_ROAST_FIRE_DARK",
            "BG_WAVE_GRADIENT_2D", "BG_KINETIC_STRIPES_2D"
        )
        val infoBgPool = listOf(
            "BG_INFO_CLEAN_SLATE", "BG_HOLO_CYBER_AURORA", "BG_LUXURY_GOLD_OBSIDIAN",
            "BG_COSMOS_NEBULA", "BG_DATA_MATRIX_DARK", "BG_SPACE_ORBIT", "BG_TECH_CIRCUIT",
            "BG_GLASS_NAVY_RAYS", "BG_ML_NEURAL", "BG_MOTION_PRISM_2D", "BG_PARTICLE_STARFIELD_2D"
        )
        val documentaryBgPool = listOf(
            "BG_DOC_ARCHIVE_SEPIA",
            "BG_DOC_ARCHIVE_ROYAL",
            "BG_CINEMA_NOIR_SPOTLIGHT",
            "BG_NIGHT_BORDER_PATROL",
            "BG_RADAR_OPS_DARK",
            "BG_NEWS_CLIPPING_DARK",
            "BG_SUNRISE_HORIZON_VILLAGE",
            "BG_COSMOS_NEBULA",
            "BG_SPACE_ORBIT",
            "BG_GLASS_NAVY_RAYS",
            "BG_DATA_MATRIX_DARK",
            "BG_MAP_TACTICAL",
            "BG_MOUNTAIN_NIGHT",
            "BG_HIGHWAY_CONVOY",
            "BG_JUSTICE_SCALE",
            "BG_PATRIOT_SUMMIT",
            "BG_AMBUSH_FOREST",
            "BG_MILITARY_GRID",
            "BG_HILLS_MIST",
            "BG_BORDER_RADAR",
            "BG_MEMORIAL_GOLD",
            "BG_LUXURY_GOLD_OBSIDIAN",
            "BG_STUDIO_DESK",
            "BG_TIME_VORTEX",
            "BG_CRIME_SIREN",
            "BG_BUSINESS_TOWER",
            "BG_TECH_CIRCUIT"
        )
        val standardBgPool = listOf(
            "BG_INFO_CLEAN_SLATE",
            "BG_LUXURY_GOLD_OBSIDIAN",
            "BG_HOLO_CYBER_AURORA",
            "BG_CINEMA_NOIR_SPOTLIGHT",
            "BG_PODCAST_STUDIO_NEON",
            "BG_DOC_ARCHIVE_ROYAL",
            "BG_ROAST_FIRE_DARK",
            "BG_FUNNY_COMIC_POP",
            "BG_MEME_NEON_GRID",
            "BG_DOC_ARCHIVE_SEPIA",
            "BG_NIGHT_BORDER_PATROL",
            "BG_RADAR_OPS_DARK",
            "BG_NEWS_CLIPPING_DARK",
            "BG_SUNRISE_HORIZON_VILLAGE",
            "BG_COSMOS_NEBULA",
            "BG_GLASS_NAVY_RAYS",
            "BG_SPACE_ORBIT",
            "BG_DATA_MATRIX_DARK",
            "BG_BREAKING_RED",
            "BG_BUSINESS_TOWER",
            "BG_TECH_CIRCUIT",
            "BG_WATER_OCEAN",
            "BG_SKY_DAYLIGHT",
            "BG_CRIME_SIREN",
            "BG_PEOPLE_COMMUNITY",
            "BG_BORDER_RADAR",
            "BG_HILLS_MIST",
            "BG_AI_MATRIX",
            "BG_SEARCHLIGHT",
            "BG_MEMORIAL_GOLD",
            "BG_MILITARY_GRID",
            "BG_PRESS_DESK",
            "BG_FLOOD_STORM",
            "BG_SKY_AURORA",
            "BG_BRAWL_IMPACT",
            "BG_MEDICAL_CLEAN",
            "BG_STOCK_MATRIX",
            "BG_HIGHWAY_NIGHT",
            "BG_VILLAGE_DAWN",
            "BG_SPORTS_ARENA",
            "BG_GLITCH_VHS",
            "BG_TIME_VORTEX",
            "BG_SPOOKY_HAUNTED",
            "BG_CELEBRATION_PARTY",
            "BG_ARMY_NAVY",
            "BG_COMIC_BURST",
            "BG_STUDIO_DESK",
            "BG_ML_NEURAL",
            "BG_MAP_TACTICAL",
            "BG_MOUNTAIN_NIGHT",
            "BG_HIGHWAY_CONVOY",
            "BG_JUSTICE_SCALE",
            "BG_PATRIOT_SUMMIT",
            "BG_AMBUSH_FOREST",
            "BG_MOTION_PRISM_2D",
            "BG_WAVE_GRADIENT_2D",
            "BG_KINETIC_STRIPES_2D",
            "BG_PARTICLE_STARFIELD_2D",
            "BG_DUOTONE_STUDIO_2D"
        )
        val bgRotationPool = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS -> roastBgPool + documentaryBgPool
            AutoContentStyle.FUNNY_MEME -> funnyBgPool + infoBgPool
            AutoContentStyle.INFORMATIVE -> infoBgPool + documentaryBgPool
            AutoContentStyle.DOCUMENTARY -> documentaryBgPool
            else -> if (documentaryMode) documentaryBgPool else standardBgPool
        }

        val recentCatalogIds = ArrayDeque<String>()
        val recentKinds = ArrayDeque<AnimatedStickerKind>()
        val recentBgs = ArrayDeque<String>()
        val kindUsageCounts = HashMap<AnimatedStickerKind, Int>()
        val bgUsageCounts = HashMap<String, Int>()
        var lastPrimaryKind: AnimatedStickerKind? = null
        var lastCategory: StickerCategory? = null
        var lastTransition: NewsTransition? = null
        var lastCardStyle: MotionCardStyle? = null
        var timelineCursorMs = 0L

        val overlayStyle = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS -> OverlayStyle.ROAST_STAMP
            AutoContentStyle.FUNNY_MEME -> OverlayStyle.AMBER_TAG
            AutoContentStyle.INFORMATIVE -> OverlayStyle.NEON_SLAM
            AutoContentStyle.DOCUMENTARY -> OverlayStyle.DARK_BOX
            else -> OverlayStyle.RED_PILL
        }

        beats.forEachIndexed { idx, beat ->
            val rawDur = (beat.endMs - beat.startMs).coerceAtLeast(1000L)
            val gapBefore = (beat.startMs - timelineCursorMs).coerceAtLeast(0L)
            val clipDur = rawDur + gapBefore

            var matchedEntries = matchCatalogForBeat(
                text = beat.text,
                recentIds = recentCatalogIds,
                recentKinds = recentKinds,
                lastPrimaryKind = lastPrimaryKind,
                kindUsageCounts = kindUsageCounts,
                lastCategory = lastCategory
            )
            // If sliced sub-beat had no direct keywords (e.g., verb tail), inspect parent cue with strict anti-repeat
            if (matchedEntries.isEmpty() && beat.parentCueText != beat.text) {
                matchedEntries = matchCatalogForBeat(
                    text = beat.parentCueText,
                    recentIds = recentCatalogIds,
                    recentKinds = recentKinds,
                    lastPrimaryKind = lastPrimaryKind,
                    kindUsageCounts = kindUsageCounts,
                    lastCategory = lastCategory
                )
            }

            val primaryEntry: StickerCatalogEntry? = matchedEntries.firstOrNull()
            val primaryCat = primaryEntry?.category ?: StickerCategory.ALERT_SOCIAL
            val candidateBgs = contextualBgsForCategory(primaryCat, primaryEntry?.sceneBgTheme)
            val lastBg = recentBgs.lastOrNull()
            val chosenBg = when (resolvedStyle) {
                AutoContentStyle.ROASTING_NEWS, AutoContentStyle.FUNNY_MEME, AutoContentStyle.INFORMATIVE ->
                    bgRotationPool.firstOrNull { it != lastBg && it !in recentBgs }
                        ?: candidateBgs.firstOrNull { it != lastBg && it !in recentBgs }
                        ?: bgRotationPool.filter { it != lastBg }.minByOrNull { bgUsageCounts[it] ?: 0 }
                        ?: bgRotationPool.first { it != lastBg }
                else ->
                    candidateBgs.firstOrNull { it != lastBg && it !in recentBgs }
                        ?: bgRotationPool.filter { it != lastBg && it !in recentBgs }.minByOrNull { bgUsageCounts[it] ?: 0 }
                        ?: candidateBgs.firstOrNull { it != lastBg }
                        ?: bgRotationPool.filter { it != lastBg }.minByOrNull { bgUsageCounts[it] ?: 0 }
                        ?: bgRotationPool.first { it != lastBg }
            }

            recentBgs.addLast(chosenBg)
            while (recentBgs.size > 10) recentBgs.removeFirst()
            bgUsageCounts[chosenBg] = (bgUsageCounts[chosenBg] ?: 0) + 1

            val sceneTitle = if (primaryEntry != null) {
                "${primaryEntry.bnTitle} Scene"
            } else {
                "${extractFocusKeyword(beat.text)} Scene"
            }

            val transitionOut = effectiveTransitions
                .firstOrNull { it != lastTransition && effectiveTransitions.indexOf(it) >= (idx % effectiveTransitions.size) }
                ?: effectiveTransitions.firstOrNull { it != lastTransition }
                ?: effectiveTransitions[idx % effectiveTransitions.size]
            lastTransition = transitionOut

            clips.add(
                MediaClip(
                    id = UUID.randomUUID().toString(),
                    uri = "scene://$chosenBg",
                    type = ClipType.ANIMATED_SCENE,
                    title = sceneTitle,
                    durationMs = clipDur,
                    sourceDurationMs = clipDur,
                    trimStartMs = 0L,
                    trimEndMs = clipDur,
                    motionPreset = motionCycle[idx % motionCycle.size],
                    transitionOut = transitionOut,
                    filter = NewsFilter.BROADCAST_CRISP,
                    sceneThemeId = "${chosenBg}_FLAT2D"
                )
            )
            timelineCursorMs += clipDur

            val beatNegated = detectNegation(beat.text)
            val cardStyle = pickMotionCardStyle(
                category = primaryCat,
                idx = idx,
                lastStyle = lastCardStyle,
                cycle = cardStyleCycle,
                contentStyle = resolvedStyle
            )
            lastCardStyle = cardStyle

            val subtextTag = styleSubtextTag(resolvedStyle, primaryCat)

            if (matchedEntries.isNotEmpty()) {
                matchedEntries.forEachIndexed { sIdx, entry ->
                    val isCardSlot = sIdx == 0
                    val xPos = when {
                        matchedEntries.size == 1 -> when (idx % 3) {
                            0 -> 0.50f
                            1 -> 0.46f
                            else -> 0.54f
                        }
                        sIdx == 0 -> 0.42f
                        else -> 0.72f
                    }
                    val yPos = when {
                        matchedEntries.size == 1 -> if (idx % 2 == 0) 0.41f else 0.44f
                        sIdx == 0 -> 0.42f
                        else -> 0.30f
                    }
                    val badge = if (isCardSlot) {
                        extractCalloutBadge(beat.text, entry.bnTitle)
                    } else {
                        ""
                    }
                    stickers.add(
                        AnimatedStickerItem(
                            kind = entry.baseKind,
                            catalogId = entry.id,
                            label = entry.bnTitle,
                            calloutBadge = badge,
                            cardSubtext = if (isCardSlot) subtextTag else "",
                            motionCardStyle = if (isCardSlot) cardStyle else MotionCardStyle.NONE,
                            isNegated = beatNegated && isCardSlot,
                            sfxKind = if (isCardSlot) inferBeatSfxKind(entry.baseKind, beatNegated, idx == 0) else AutoSfxKind.NONE,
                            startMs = beat.startMs,
                            endMs = beat.endMs,
                            xNorm = xPos,
                            yNorm = yPos,
                            scale = if (isCardSlot) (if (documentaryMode || resolvedStyle == AutoContentStyle.DOCUMENTARY) 1.04f else 1.08f) else 0.74f,
                            motion = entry.motion
                        )
                    )
                    recentCatalogIds.addLast(entry.id)
                    while (recentCatalogIds.size > 24) recentCatalogIds.removeFirst()
                    recentKinds.addLast(entry.baseKind)
                    while (recentKinds.size > 10) recentKinds.removeFirst()
                    kindUsageCounts[entry.baseKind] = (kindUsageCounts[entry.baseKind] ?: 0) + 1
                    if (isCardSlot) {
                        lastPrimaryKind = entry.baseKind
                    }
                }
                lastCategory = primaryEntry?.category
            } else {
                val focus = extractFocusKeyword(beat.text).ifBlank { "BREAKING" }
                val badge = extractCalloutBadge(beat.text, focus)
                val fallbackKind = when (resolvedStyle) {
                    AutoContentStyle.ROASTING_NEWS -> AnimatedStickerKind.ROAST_FIRE_MIC
                    AutoContentStyle.FUNNY_MEME -> AnimatedStickerKind.LAUGH_LOL_BURST
                    AutoContentStyle.INFORMATIVE -> AnimatedStickerKind.BRAIN_GENIUS_GLOW
                    else -> AnimatedStickerKind.DYNAMIC_KEYWORD_CARD
                }
                stickers.add(
                    AnimatedStickerItem(
                        kind = fallbackKind,
                        catalogId = if (fallbackKind == AnimatedStickerKind.DYNAMIC_KEYWORD_CARD) "ui_dynamic_keyword" else "",
                        label = focus,
                        calloutBadge = badge,
                        cardSubtext = subtextTag,
                        motionCardStyle = cardStyle,
                        isNegated = beatNegated,
                        sfxKind = inferBeatSfxKind(fallbackKind, beatNegated, idx == 0),
                        startMs = beat.startMs,
                        endMs = beat.endMs,
                        xNorm = 0.50f,
                        yNorm = 0.42f,
                        scale = 1.08f,
                        motion = fallbackKind.defaultMotion
                    )
                )
                lastPrimaryKind = fallbackKind
                lastCategory = StickerCategory.ALERT_SOCIAL
            }

            // Inject punchy kinetic upper-zone floating TextOverlay callouts on rhythmic beats
            if (idx % 2 == 0 && overlays.size < 8) {
                val hookText = extractCalloutBadge(beat.text, primaryEntry?.bnTitle ?: "FOCUS").uppercase()
                if (hookText.length >= 2) {
                    overlays.add(
                        TextOverlayItem(
                            text = hookText,
                            startMs = beat.startMs,
                            endMs = beat.endMs,
                            xNorm = 0.50f,
                            yNorm = if (idx % 4 == 0) 0.14f else 0.17f,
                            scale = if (resolvedStyle == AutoContentStyle.ROASTING_NEWS || resolvedStyle == AutoContentStyle.FUNNY_MEME) 1.05f else 0.92f,
                            style = overlayStyle,
                            textColorArgb = 0xFFFFFFFFL
                        )
                    )
                }
            }
        }

        val (subPreset, subAnim) = when (resolvedStyle) {
            AutoContentStyle.ROASTING_NEWS -> SubtitlePresetStyle.ROAST_CRIMSON to SubtitleAnimation.GLITCH_FLICKER
            AutoContentStyle.FUNNY_MEME -> SubtitlePresetStyle.MEME_IMPACT to SubtitleAnimation.BOUNCE_WORD
            AutoContentStyle.INFORMATIVE -> SubtitlePresetStyle.KINETIC_NEON to SubtitleAnimation.WORD_HIGHLIGHT
            AutoContentStyle.DOCUMENTARY -> SubtitlePresetStyle.DOC_WORD_BOX to SubtitleAnimation.WORD_HIGHLIGHT
            else -> SubtitlePresetStyle.HIGHLIGHTER_PEN to SubtitleAnimation.POP_IN
        }

        return GeneratedStoryboardResult(
            sceneClips = clips,
            stickers = stickers,
            cues = cues,
            textOverlays = overlays,
            detectedStyle = resolvedStyle,
            recommendedSubPreset = subPreset,
            recommendedSubAnim = subAnim
        )
    }

    private fun styleSubtextTag(style: AutoContentStyle, category: StickerCategory): String = when (style) {
        AutoContentStyle.ROASTING_NEWS -> "ROAST DESK • HOT TAKE"
        AutoContentStyle.FUNNY_MEME -> "FUNNY & MEME CUT"
        AutoContentStyle.INFORMATIVE -> "EXPLAINER • FACT FILE"
        AutoContentStyle.DOCUMENTARY -> "DOC ARCHIVE • ${categoryCardSubtext(category)}"
        else -> categoryCardSubtext(category)
    }

    private fun pickMotionCardStyle(
        category: StickerCategory,
        idx: Int,
        lastStyle: MotionCardStyle?,
        cycle: List<MotionCardStyle>,
        contentStyle: AutoContentStyle = AutoContentStyle.BREAKING_NEWS
    ): MotionCardStyle {
        val preferred = when {
            contentStyle == AutoContentStyle.ROASTING_NEWS && idx % 2 == 0 -> MotionCardStyle.ROAST_MEME_CARD
            contentStyle == AutoContentStyle.FUNNY_MEME && idx % 2 == 0 -> MotionCardStyle.COMIC_POP_CARD
            contentStyle == AutoContentStyle.INFORMATIVE && idx % 2 == 0 -> MotionCardStyle.CYBER_KINETIC_CARD
            contentStyle == AutoContentStyle.DOCUMENTARY && idx % 2 == 0 -> MotionCardStyle.DOC_CHRONICLE_CARD
            category == StickerCategory.MILITARY_BORDER || category == StickerCategory.FORCES_DEFENSE || category == StickerCategory.WAR_FIGHT ->
                MotionCardStyle.TACTICAL_HUD_CARD
            category == StickerCategory.CRIME_CONFLICT || category == StickerCategory.ALERT_SOCIAL || category == StickerCategory.GOV_CARD ->
                MotionCardStyle.EDITORIAL_FRAME
            category == StickerCategory.TECH_MONEY || category == StickerCategory.BUSINESS_CORP || category == StickerCategory.ENERGY_INDUSTRY ->
                MotionCardStyle.CYBER_KINETIC_CARD
            else -> cycle[idx % cycle.size]
        }
        return if (preferred != lastStyle) {
            preferred
        } else {
            cycle.firstOrNull { it != lastStyle && cycle.indexOf(it) >= (idx % cycle.size) }
                ?: cycle.first { it != lastStyle }
        }
    }

    private fun categoryCardSubtext(category: StickerCategory): String = when (category) {
        StickerCategory.MILITARY_BORDER, StickerCategory.FORCES_DEFENSE -> "DEFENSE & BORDER"
        StickerCategory.WAR_FIGHT -> "CONFLICT REPORT"
        StickerCategory.CRIME_CONFLICT -> "CRIME & SECURITY"
        StickerCategory.HEALTH_RESCUE -> "MEDICAL & RESCUE"
        StickerCategory.FAMILY_LIFE -> "HUMAN STORY"
        StickerCategory.GOV_CARD -> "GOVERNMENT & LAW"
        StickerCategory.ENERGY_INDUSTRY -> "POWER & INDUSTRY"
        StickerCategory.BUSINESS_CORP -> "ECONOMY & TRADE"
        StickerCategory.TECH_MONEY -> "TECH & DATA"
        StickerCategory.ISLAMIC_CULTURE -> "CULTURE & FAITH"
        StickerCategory.RIVER_BOAT, StickerCategory.WATER_SKY -> "RIVER & WEATHER"
        StickerCategory.AIR_SKY -> "AVIATION & SKY"
        StickerCategory.CITY_ROAD -> "URBAN & TRANSIT"
        StickerCategory.HOUSE_NATURE, StickerCategory.ANIMALS -> "NATURE & REGION"
        StickerCategory.TIME_EVENT -> "TIMELINE & HISTORY"
        else -> "NEWS VISUAL CARD"
    }

    private fun inferBeatSfxKind(
        kind: AnimatedStickerKind,
        isNegated: Boolean,
        isFirstBeat: Boolean
    ): AutoSfxKind {
        if (isNegated || kind == AnimatedStickerKind.STAMP_REJECT_X || kind == AnimatedStickerKind.PROS_COMPARISON_ROW) {
            return AutoSfxKind.ALERT_BUZZ
        }
        if (isFirstBeat) return AutoSfxKind.IMPACT_BOOM
        return when (kind) {
            AnimatedStickerKind.EXPLOSION,
            AnimatedStickerKind.MISSILE_ROCKET,
            AnimatedStickerKind.AMBUSH_RADAR,
            AnimatedStickerKind.ROCKET_SPACE,
            AnimatedStickerKind.EARTHQUAKE,
            AnimatedStickerKind.SPLIT_BORDER_FACEOFF,
            AnimatedStickerKind.NEWS_CLIPPING_3D,
            AnimatedStickerKind.MEGA_TEXT_SLAM,
            AnimatedStickerKind.SPOTLIGHT_TROPHY,
            AnimatedStickerKind.MEGAPHONE_BLAST_WAVES,
            AnimatedStickerKind.ROCKET_ORBIT_LOOP,
            AnimatedStickerKind.SPOTLIGHT_STAGE_BEAM,
            AnimatedStickerKind.CINEMA_CLAPPER_SLATE,
            AnimatedStickerKind.GOLD_CROWN_VIP -> AutoSfxKind.IMPACT_BOOM

            AnimatedStickerKind.GRID_MATRIX_COUNTER,
            AnimatedStickerKind.STEP_NUMBER_BADGE,
            AnimatedStickerKind.COUNTDOWN_TIMER,
            AnimatedStickerKind.CHART_UP,
            AnimatedStickerKind.PRICE_DROP_CHART,
            AnimatedStickerKind.PIE_STATS_CHART,
            AnimatedStickerKind.BROWSER_SEARCH_BAR,
            AnimatedStickerKind.INFO_STAMP_TABLE,
            AnimatedStickerKind.SECURITY_GAUGE_DOME,
            AnimatedStickerKind.NUMBER_STAT_POP,
            AnimatedStickerKind.BRAIN_GENIUS_GLOW,
            AnimatedStickerKind.LOADING_PROGRESS_BAR,
            AnimatedStickerKind.STOPWATCH_CHRONO,
            AnimatedStickerKind.COIN_STACK_GROW,
            AnimatedStickerKind.WAVE_EQUALIZER_3D,
            AnimatedStickerKind.DNA_HELIX_SCIENCE,
            AnimatedStickerKind.TIMELINE_MILESTONE_ARC,
            AnimatedStickerKind.WEATHER_RADAR_DOPPLER -> AutoSfxKind.DATA_TICK

            AnimatedStickerKind.ORBIT_SATELLITE_BEAM,
            AnimatedStickerKind.SERVER_RACK_STREAM,
            AnimatedStickerKind.QR_SCAN_CARD,
            AnimatedStickerKind.FILE_TRANSFER_LINK,
            AnimatedStickerKind.VERIFY_APPROVAL_STAMP,
            AnimatedStickerKind.TECH_CHIP,
            AnimatedStickerKind.AI_ROBOT,
            AnimatedStickerKind.ML_NEURAL_NET,
            AnimatedStickerKind.MAGNIFY_INSPECT,
            AnimatedStickerKind.BORDER_COUNTRY_MAP,
            AnimatedStickerKind.NEON_RING_PULSE,
            AnimatedStickerKind.CHECKMARK_SUCCESS_DRAW,
            AnimatedStickerKind.SOCIAL_SHARE_NETWORK,
            AnimatedStickerKind.BREAKING_TICKER_CUBE,
            AnimatedStickerKind.MAGIC_SPARKLE_STAR,
            AnimatedStickerKind.HOLO_GLOBE_WIRE,
            AnimatedStickerKind.CYBER_LOCK_VAULT,
            AnimatedStickerKind.CRYPTO_DIAMOND_GEM,
            AnimatedStickerKind.MEDAL_RIBBON_HONOR,
            AnimatedStickerKind.AUDIO_VINYL_SPIN -> AutoSfxKind.TECH_CHIME

            AnimatedStickerKind.BREAKING_SIREN,
            AnimatedStickerKind.FIGHT_CLASH,
            AnimatedStickerKind.ACCIDENT_CRASH,
            AnimatedStickerKind.KNIFE_DAGGER,
            AnimatedStickerKind.PUNCH_BRAWL,
            AnimatedStickerKind.URGENT_QUESTION_BANNER,
            AnimatedStickerKind.DRONE_BORDER_FLEET,
            AnimatedStickerKind.DEFENSE_SWEEP_RADAR,
            AnimatedStickerKind.ROAST_FIRE_MIC,
            AnimatedStickerKind.CLOWN_EXPOSE_BADGE,
            AnimatedStickerKind.CAP_LIE_DETECTOR,
            AnimatedStickerKind.BROKEN_HEART_DRAMA,
            AnimatedStickerKind.SUBSCRIBE_BELL_SWING,
            AnimatedStickerKind.MAGNET_VIRAL_PULL,
            AnimatedStickerKind.LIVE_STREAM_PULSE,
            AnimatedStickerKind.PODCAST_STUDIO_MIC -> AutoSfxKind.ALERT_BUZZ

            else -> AutoSfxKind.POP_BUBBLE
        }
    }

    private fun contextualBgsForCategory(category: StickerCategory, preferredTheme: String?): List<String> {
        val list = mutableListOf<String>()
        if (!preferredTheme.isNullOrBlank()) list.add(preferredTheme)
        when (category) {
            StickerCategory.MILITARY_BORDER, StickerCategory.FORCES_DEFENSE ->
                list.addAll(listOf("BG_RADAR_OPS_DARK", "BG_NIGHT_BORDER_PATROL", "BG_MILITARY_GRID", "BG_ARMY_NAVY", "BG_MAP_TACTICAL", "BG_PATRIOT_SUMMIT", "BG_SPACE_ORBIT"))
            StickerCategory.WAR_FIGHT ->
                list.addAll(listOf("BG_AMBUSH_FOREST", "BG_BORDER_RADAR", "BG_CRIME_SIREN", "BG_BRAWL_IMPACT"))
            StickerCategory.CRIME_CONFLICT ->
                list.addAll(listOf("BG_CRIME_SIREN", "BG_BRAWL_IMPACT", "BG_JUSTICE_SCALE", "BG_BREAKING_RED", "BG_CINEMA_NOIR_SPOTLIGHT"))
            StickerCategory.HEALTH_RESCUE ->
                list.addAll(listOf("BG_MEDICAL_CLEAN", "BG_SEARCHLIGHT", "BG_HOSPITAL_PULSE", "BG_GLASS_NAVY_RAYS", "BG_HOLO_CYBER_AURORA"))
            StickerCategory.FAMILY_LIFE ->
                list.addAll(listOf("BG_MEMORIAL_GOLD", "BG_PEOPLE_COMMUNITY", "BG_VILLAGE_DAWN", "BG_COSMOS_NEBULA", "BG_DOC_ARCHIVE_ROYAL"))
            StickerCategory.SOCIAL_BRANDS, StickerCategory.BACKGROUNDS ->
                list.addAll(listOf("BG_MOTION_PRISM_2D", "BG_PODCAST_STUDIO_NEON", "BG_COSMOS_NEBULA", "BG_SOCIAL_NEON", "BG_DUOTONE_STUDIO_2D", "BG_GLASS_NAVY_RAYS", "BG_STUDIO_DESK"))
            StickerCategory.GOV_CARD ->
                list.addAll(listOf("BG_GLASS_NAVY_RAYS", "BG_PARLIAMENT_GOLD", "BG_DOC_ARCHIVE_ROYAL", "BG_JUSTICE_SCALE", "BG_COURT_SLATE"))
            StickerCategory.ENERGY_INDUSTRY ->
                list.addAll(listOf("BG_POWER_GRID", "BG_CONSTRUCTION", "BG_HIGHWAY_CONVOY", "BG_SPACE_ORBIT"))
            StickerCategory.BUSINESS_CORP ->
                list.addAll(listOf("BG_LUXURY_GOLD_OBSIDIAN", "BG_COSMOS_NEBULA", "BG_BUSINESS_TOWER", "BG_DUOTONE_STUDIO_2D", "BG_GLASS_NAVY_RAYS", "BG_STOCK_MATRIX"))
            StickerCategory.WATER_SKY ->
                list.addAll(listOf("BG_WATER_OCEAN", "BG_WAVE_GRADIENT_2D", "BG_FLOOD_STORM", "BG_SKY_AURORA", "BG_CYCLONE_EYE"))
            StickerCategory.ISLAMIC_CULTURE ->
                list.addAll(listOf("BG_ISLAMIC_NIGHT", "BG_MEMORIAL_GOLD", "BG_VILLAGE_DAWN", "BG_DOC_ARCHIVE_ROYAL"))
            StickerCategory.SPORTS_EDU ->
                list.addAll(listOf("BG_SPORTS_ARENA", "BG_LUXURY_GOLD_OBSIDIAN", "BG_COSMOS_NEBULA", "BG_SKY_DAYLIGHT"))
            StickerCategory.AIR_SKY ->
                list.addAll(listOf("BG_NIGHT_BORDER_PATROL", "BG_PARTICLE_STARFIELD_2D", "BG_SPACE_ORBIT", "BG_SKY_DAYLIGHT", "BG_SKY_AURORA", "BG_MOUNTAIN_NIGHT"))
            StickerCategory.RIVER_BOAT ->
                list.addAll(listOf("BG_RIVER_PADMA", "BG_WATER_OCEAN", "BG_FLOOD_STORM"))
            StickerCategory.CITY_ROAD ->
                list.addAll(listOf("BG_HIGHWAY_NIGHT", "BG_HIGHWAY_CONVOY", "BG_CITY_SUNSET", "BG_CONSTRUCTION"))
            StickerCategory.HOUSE_NATURE, StickerCategory.ANIMALS ->
                list.addAll(listOf("BG_SUNRISE_HORIZON_VILLAGE", "BG_HILLS_MIST", "BG_MOUNTAIN_NIGHT", "BG_VILLAGE_DAWN"))
            StickerCategory.PEOPLE_NEWS ->
                list.addAll(listOf("BG_NEWS_CLIPPING_DARK", "BG_CINEMA_NOIR_SPOTLIGHT", "BG_PODCAST_STUDIO_NEON", "BG_COSMOS_NEBULA", "BG_PEOPLE_COMMUNITY", "BG_PRESS_DESK", "BG_GLASS_NAVY_RAYS"))
            StickerCategory.TECH_MONEY ->
                list.addAll(listOf("BG_DATA_MATRIX_DARK", "BG_HOLO_CYBER_AURORA", "BG_MOTION_PRISM_2D", "BG_SPACE_ORBIT", "BG_GLASS_NAVY_RAYS", "BG_TECH_CIRCUIT", "BG_AI_MATRIX"))
            StickerCategory.DOODLE_VFX ->
                list.addAll(listOf("BG_MOTION_PRISM_2D", "BG_HOLO_CYBER_AURORA", "BG_WAVE_GRADIENT_2D", "BG_KINETIC_STRIPES_2D", "BG_COSMOS_NEBULA", "BG_COMIC_BURST", "BG_GLITCH_VHS"))
            StickerCategory.CARTOON_SPOOKY ->
                list.addAll(listOf("BG_SPOOKY_HAUNTED", "BG_PODCAST_STUDIO_NEON", "BG_DUOTONE_STUDIO_2D", "BG_COMIC_BURST", "BG_CELEBRATION_PARTY"))
            StickerCategory.TIME_EVENT ->
                list.addAll(listOf("BG_DOC_ARCHIVE_ROYAL", "BG_SUNRISE_HORIZON_VILLAGE", "BG_PARTICLE_STARFIELD_2D", "BG_COSMOS_NEBULA", "BG_TIME_VORTEX", "BG_GLASS_NAVY_RAYS"))
            StickerCategory.ALERT_SOCIAL, StickerCategory.ALL ->
                list.addAll(listOf("BG_KINETIC_STRIPES_2D", "BG_CINEMA_NOIR_SPOTLIGHT", "BG_NEWS_CLIPPING_DARK", "BG_GLASS_NAVY_RAYS", "BG_COSMOS_NEBULA", "BG_BREAKING_RED", "BG_PRESS_DESK"))
        }
        return list.distinct()
    }

    private fun defaultBgForCategory(category: StickerCategory): String =
        contextualBgsForCategory(category, null).first()

    fun categoryAccentDescription(category: StickerCategory): String = when (category) {
        StickerCategory.SOCIAL_BRANDS -> "Social Media & Brand Backdrop"
        StickerCategory.BACKGROUNDS -> "Studio Motion Background"
        StickerCategory.MILITARY_BORDER -> "Border & Tactical Force Backdrop"
        StickerCategory.WAR_FIGHT -> "Conflict & Incident Backdrop"
        StickerCategory.CRIME_CONFLICT -> "Crime, Knife & Brawl Backdrop"
        StickerCategory.HEALTH_RESCUE -> "Search, Medical & Rescue Backdrop"
        StickerCategory.FAMILY_LIFE -> "Family, Memorial & Tribute Backdrop"
        StickerCategory.GOV_CARD -> "Government & Official Card Backdrop"
        StickerCategory.ENERGY_INDUSTRY -> "Power, Gas & Industry Backdrop"
        StickerCategory.BUSINESS_CORP -> "Business, Corporate & Trade Backdrop"
        StickerCategory.WATER_SKY -> "Water, Flood, Sky & Cosmos Backdrop"
        StickerCategory.ISLAMIC_CULTURE -> "Islamic & Cultural Backdrop"
        StickerCategory.SPORTS_EDU -> "Sports & Education Backdrop"
        StickerCategory.AIR_SKY -> "Aviation & Sky Backdrop"
        StickerCategory.RIVER_BOAT -> "River & Maritime Backdrop"
        StickerCategory.CITY_ROAD -> "Urban Metro & Road Backdrop"
        StickerCategory.HOUSE_NATURE -> "Hills, Nature & Township Backdrop"
        StickerCategory.PEOPLE_NEWS -> "People, Citizens & Press Backdrop"
        StickerCategory.ANIMALS -> "Wildlife & Nature Backdrop"
        StickerCategory.TECH_MONEY -> "Tech, AI, Market & Chart Backdrop"
        StickerCategory.FORCES_DEFENSE -> "Army, Navy & Drone Strike Backdrop"
        StickerCategory.DOODLE_VFX -> "Arrows, Doodle, Glitch & Light VFX Backdrop"
        StickerCategory.CARTOON_SPOOKY -> "Comic, Cartoon & Spooky Ghost Backdrop"
        StickerCategory.TIME_EVENT -> "Countdown, Calendar & Time Vortex Backdrop"
        StickerCategory.ALERT_SOCIAL, StickerCategory.ALL -> "Breaking News Backdrop"
    }
}
