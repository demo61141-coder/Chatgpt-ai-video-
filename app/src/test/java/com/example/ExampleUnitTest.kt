package com.example

import com.example.engine.AudioMixEncoder
import com.example.engine.OfflineStoryboardEngine
import com.example.engine.ProceduralBgmSynth
import com.example.engine.SrtParser
import com.example.engine.YuvConverter
import com.example.model.AnimatedStickerKind
import com.example.model.AudioConfig
import com.example.model.AutoContentStyle
import com.example.model.AutoSfxKind
import com.example.model.ClipType
import com.example.model.MediaClip
import com.example.model.MotionCardStyle
import com.example.model.NewsProject
import com.example.model.NewsTemplateCatalog
import com.example.model.NewsTransition
import com.example.model.PhotoMotionPreset
import com.example.model.StickerCatalogRegistry
import com.example.model.StickerCategory
import com.example.model.StickerMotion
import com.example.model.SubtitleCue
import com.example.model.SubtitlePresetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.math.abs

class ExampleUnitTest {

    @Test
    fun templates_motions_and_transitions_are_complete() {
        assertTrue(NewsTemplateCatalog.templates.size >= 12)
        assertTrue(PhotoMotionPreset.entries.size >= 10)
        assertTrue(NewsTransition.entries.size >= 10)
    }

    @Test
    fun project_totalDuration_and_transition_offsets_are_exact() {
        val project = NewsProject(
            clips = listOf(
                MediaClip(uri = "drawable://img_sample_news_city", type = ClipType.PHOTO, durationMs = 3000L, speed = 1.0f),
                MediaClip(uri = "drawable://img_sample_news_tech", type = ClipType.PHOTO, durationMs = 4000L, speed = 2.0f),
                MediaClip(uri = "drawable://img_studio_hero", type = ClipType.PHOTO, durationMs = 3000L, speed = 1.0f)
            ),
            audio = AudioConfig(sfxOnTransitions = true)
        )
        assertEquals(8000L, project.totalDurationMs)
        val offsets = AudioMixEncoder.computeTransitionSampleIndices(project)
        assertEquals(2, offsets.size)
        assertEquals((3000L * 44100L) / 1000L, offsets[0])
        assertEquals((5000L * 44100L) / 1000L, offsets[1])
    }

    @Test
    fun yuvConverter_produces_valid_semiPlanar_and_planar_yuv420() {
        val w = 16
        val h = 16
        val argb = IntArray(w * h) { idx ->
            if (idx < (w * h) / 2) 0xFFE11D48.toInt() else 0xFF06B6D4.toInt()
        }
        val expectedSize = w * h * 3 / 2

        val semiBuf = ByteBuffer.allocate(expectedSize)
        YuvConverter.writeArgbToYuvBuffer(argb, w, h, semiBuf, semiPlanar = true)
        val topY = semiBuf.get(0).toInt() and 0xFF
        val bottomY = semiBuf.get(w * h - 1).toInt() and 0xFF
        assertTrue(topY != bottomY)

        val planarBuf = ByteBuffer.allocate(expectedSize)
        YuvConverter.writeArgbToYuvBuffer(argb, w, h, planarBuf, semiPlanar = false)
        assertTrue(planarBuf.get(w * h) != planarBuf.get(w * h + (w * h / 4)))
    }

    @Test
    fun procedural_bgm_and_transition_sfx_are_nonSilent() {
        val bed = ProceduralBgmSynth.generateLoopPcm("urgent_pulse")
        assertTrue(bed.any { abs(it.toInt()) > 500 })

        val sfx = ProceduralBgmSynth.generateTransitionSfxPcm()
        assertTrue(sfx.any { abs(it.toInt()) > 500 })
    }

    @Test
    fun srtParser_parses_bengali_and_english_cues_correctly() {
        val rawSrt = """
            |${'\uFEFF'}1
            |00:00:01,250 --> 00:00:04,500
            |<i>ঢাকার শাহজালাল</i>
            |আন্তর্জাতিক বিমানবন্দরে
            |
            |2
            |00:00:05.000 --> 00:00:08,100
            |Breaking News Update
        """.trimMargin()

        val cues = SrtParser.parse(rawSrt)
        assertEquals(2, cues.size)
        assertEquals(1250L, cues[0].startMs)
        assertEquals(4500L, cues[0].endMs)
        assertEquals("ঢাকার শাহজালাল\nআন্তর্জাতিক বিমানবন্দরে", cues[0].text)
        assertEquals(5000L, cues[1].startMs)
        assertEquals(8100L, cues[1].endMs)
        assertEquals("Breaking News Update", cues[1].text)
    }

    @Test
    fun offlineStoryboard_matches_az_keywords_and_builds_animated_scenes() {
        val script = """
            00:00 - 00:03 সীমান্তে যুদ্ধ ও গুলি বিনিময় শুরু
            00:03 - 00:06 পদ্মা নদীতে লঞ্চ ও নৌকা চলাচল করছে
            00:06 - 00:09 শহরের রাস্তায় গাড়ি ও গাছপালা দেখা যাচ্ছে
            00:09 - 00:12 আকাশে বিমান ও পাখি উড়ছে
        """.trimIndent()

        val cues = OfflineStoryboardEngine.parseScriptToTimedCues(script)
        assertEquals(4, cues.size)

        val warMatch = OfflineStoryboardEngine.matchStickersForText(cues[0].text)
        assertTrue(warMatch.any { it.category == StickerCategory.WAR_FIGHT })

        val riverMatch = OfflineStoryboardEngine.matchStickersForText(cues[1].text)
        assertTrue(riverMatch.any { it == AnimatedStickerKind.RIVER_LAUNCH || it == AnimatedStickerKind.RIVER_WAVES })

        val board = OfflineStoryboardEngine.generateStoryboard(
            cues = cues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT)
        )
        assertEquals(4, board.sceneClips.size)
        assertTrue(board.sceneClips.all { it.type == ClipType.ANIMATED_SCENE })
        assertTrue(board.stickers.size >= 4)
        assertTrue(AnimatedStickerKind.entries.size >= 60)
    }

    @Test
    fun offlineStoryboard_handles_news_domains_and_random_unknown_keywords() {
        val cases = listOf(
            "মহাসড়কে ভয়াবহ দুর্ঘটনায় এক্সিডেন্ট হয়েছে" to AnimatedStickerKind.ACCIDENT_CRASH,
            "হাসপাতালে অনেক মানুষ আহত অবস্থায় ভর্তি" to AnimatedStickerKind.INJURED_MEDICAL,
            "ঘটনাস্থলে তিনজন নিহত হয়েছেন" to AnimatedStickerKind.CASUALTY_TRIBUTE,
            "বিদ্যুতের লোডশেডিং বেড়ে গেছে" to AnimatedStickerKind.ELECTRIC_POWER,
            "রান্নার গ্যাস সিলিন্ডার সংকট" to AnimatedStickerKind.GAS_CYLINDER,
            "নিত্যপণ্যের বাজারে পণ্যের দাম ও চার্ট" to AnimatedStickerKind.GOODS_MARKET,
            "সরকারি চাকরি নিয়োগ বিজ্ঞপ্তি প্রকাশ" to AnimatedStickerKind.JOB_CAREER,
            "ইসলামিক জলসা ও মসজিদে নামাজ" to AnimatedStickerKind.MOSQUE_ISLAMIC,
            "সরকার সংসদে নতুন আইন পাস করেছে" to AnimatedStickerKind.GOVERNMENT_PARLIAMENT,
            "নতুন স্মার্ট কার্ড ও এনআইডি বিতরণ" to AnimatedStickerKind.ID_CARD_PASSPORT
        )
        cases.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence' but got $matched", expectedKind in matched)
        }

        // Completely random unknown words should generate a DYNAMIC_KEYWORD_CARD with extracted keyword
        val randomSentence = "আজকে ক্যাকটাস উদ্ভিদের জেরোফাইটিক রূপান্তর প্রক্রিয়া"
        val fallback = OfflineStoryboardEngine.matchVisualForSentence(randomSentence)
        assertEquals(1, fallback.size)
        assertEquals(AnimatedStickerKind.DYNAMIC_KEYWORD_CARD, fallback.first().first)
        assertTrue(fallback.first().second.isNotBlank())
    }

    @Test
    fun catalog_has_over_550_items_and_user_srt_produces_varied_multibeat_visuals() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 550+ stickers, got ${all.size}", all.size >= 550)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)
        assertTrue(all.any { it.category == StickerCategory.SOCIAL_BRANDS && it.id == "brand_facebook" })
        assertTrue(all.any { it.category == StickerCategory.SOCIAL_BRANDS && it.id == "brand_youtube" })
        assertTrue(all.any { it.category == StickerCategory.BACKGROUNDS })

        val bandarbanSrt = """
            1
            00:00:00,000 --> 00:00:10,520
            বান্দরবানের সীমান্তে সশস্ত্র গোষ্ঠী কুকি চিন ন্যাশনাল ফ্রন্টের সঙ্গে গোলাগুলিতে নিহত বিজিবি সদস্য সিপাহি রাজন চন্দ্র রায়ের মরদেহ শনিবার রাষ্ট্রীয় মর্যাদায় দাহ করা হয়েছে।

            2
            00:00:11,020 --> 00:00:18,980
            হেলিকপ্টারে করে তাঁর মরদেহ ময়মনসিংহের ঈশ্বরগঞ্জ উপজেলার কুমারুলী গ্রামের বাড়িতে নেওয়া হলে স্বজন ও এলাকাবাসী কান্নায় ভেঙে পড়েন।

            3
            00:00:19,480 --> 00:00:31,410
            গত বৃহস্পতিবার বিকেলে বান্দরবানের রুমা উপজেলার হাতিছড়া সীমান্ত এলাকায় সীমান্ত সড়ক নির্মাণ প্রকল্পের কাজের সময় কেএনএফের সঙ্গে গোলাগুলিতে এক সেনাসদস্য ও তিন বিজিবি সদস্য নিহত হন।

            4
            00:00:31,910 --> 00:00:42,480
            বিজিবির মহাপরিচালক মেজর জেনারেল মোহাম্মদ আশরাফুজ্জামান সিদ্দিকী জানিয়েছেন, এই হামলা পূর্বপরিকল্পিত এবং পার্বত্য চট্টগ্রামে অশান্তি সৃষ্টি করাই এর উদ্দেশ্য।

            5
            00:00:42,980 --> 00:00:50,600
            এই ঘটনায় এক বিজিবি সদস্য ও দুই বেসামরিক গাড়িচালক এখনো নিখোঁজ রয়েছেন এবং তাঁদের সন্ধানে উদ্ধার অভিযান চলছে।

            6
            00:00:51,100 --> 00:00:57,610
            সিপাহি রাজন চন্দ্র রায়ের স্ত্রী ও দুই শিশুসন্তানকে হারিয়ে পরিবারে নেমে এসেছে গভীর শোক ও অনিশ্চয়তা।

            7
            00:00:58,110 --> 00:01:07,840
            সীমান্তের নিরাপত্তায় নিয়োজিত সদস্যদের এমন আত্মত্যাগ ও পাহাড়ে সশস্ত্র হামলার ঘটনা দেশের নিরাপত্তা ও শান্তি নিয়ে নতুন করে প্রশ্ন তুলেছে।
        """.trimIndent()

        val cues = SrtParser.parse(bandarbanSrt)
        assertEquals(7, cues.size)

        val board = OfflineStoryboardEngine.generateStoryboard(
            cues = cues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT, NewsTransition.ZOOM_CUT)
        )

        // Long 7-12s cues must subdivide into >= 22 rapid dynamic visual beats (~2.1s each)
        assertTrue("Expected >= 22 beats, got ${board.sceneClips.size}", board.sceneClips.size >= 22)
        assertTrue("Expected >= 22 diverse stickers, got ${board.stickers.size}", board.stickers.size >= 22)

        // Ensure rich diversity of distinct sticker IDs across the 7 cues
        val distinctCatalogIds = board.stickers.map { it.catalogId }.distinct()
        assertTrue("Expected >= 14 distinct stickers, got $distinctCatalogIds", distinctCatalogIds.size >= 14)

        // Adjacent scene backdrops must not stay identical across beats
        val sameBgConsecutive = board.sceneClips.zipWithNext().count { (a, b) -> a.sceneThemeId == b.sceneThemeId }
        assertEquals(0, sameBgConsecutive)
    }

    @Test
    fun catalog_has_over_1650_items_and_audio_sync_covers_new_domains() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 1650+ stickers, got ${all.size}", all.size >= 1650)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        val domainChecks = listOf(
            "স্টার্টআপ ব্যবসা ও কোম্পানি বিনিয়োগ" to setOf(AnimatedStickerKind.BUSINESS_OFFICE, AnimatedStickerKind.HANDSHAKE, AnimatedStickerKind.MONEY_COIN, AnimatedStickerKind.CHART_UP, AnimatedStickerKind.GLOBE_TRADE),
            "কৃত্রিম বুদ্ধিমত্তা এআই ও সফটওয়্যার টেকনোলজি" to setOf(AnimatedStickerKind.AI_ROBOT, AnimatedStickerKind.LAPTOP_CODE, AnimatedStickerKind.TECH_CHIP),
            "বিশুদ্ধ পানি সরবরাহ ও বন্যা পরিস্থিতি" to setOf(AnimatedStickerKind.WATER_DROP, AnimatedStickerKind.FLOOD_SUBMERGE, AnimatedStickerKind.RIVER_WAVES),
            "নীল আকাশ মেঘ ও রাতের তারা" to setOf(AnimatedStickerKind.SKY_CLOUDS, AnimatedStickerKind.MOON_STARS, AnimatedStickerKind.RAINBOW_SKY),
            "সাধারণ মানুষ পরিবার ও নাগরিক" to setOf(AnimatedStickerKind.MAN_ANCHOR, AnimatedStickerKind.FAMILY_GROUP, AnimatedStickerKind.WOMAN_PERSON, AnimatedStickerKind.CROWD_PEOPLE),
            "চাকু ও ছুরি ধরে ছিনতাই ঘটনা" to setOf(AnimatedStickerKind.KNIFE_DAGGER),
            "রাস্তায় দুই পক্ষের মারামারি ও হাতাহাতি" to setOf(AnimatedStickerKind.PUNCH_BRAWL, AnimatedStickerKind.FIGHT_CLASH)
        )
        domainChecks.forEach { (sentence, expectedSet) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected any of $expectedSet for '$sentence', got $matched", matched.any { it in expectedSet })
        }

        // Plain script paired with 45s uploaded audio must span the full 45s duration cleanly
        val audioCues = OfflineStoryboardEngine.parseScriptToTimedCues(
            rawScript = "ব্যবসা ও টেকনোলজি এগিয়ে যাচ্ছে। পানির সংকট ও আকাশে মেঘ জমেছে। মানুষ চাকু ও মারামারি থেকে মুক্তি চায়।",
            totalAudioMs = 45_000L
        )
        assertEquals(45_000L, audioCues.last().endMs)
        val audioBoard = OfflineStoryboardEngine.generateStoryboard(
            cues = audioCues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT)
        )
        assertTrue("Expected >= 14 audio-synced visual beats for 45s audio, got ${audioBoard.sceneClips.size}", audioBoard.sceneClips.size >= 14)
        assertEquals(0, audioBoard.sceneClips.zipWithNext().count { (a, b) -> a.sceneThemeId == b.sceneThemeId })
    }

    @Test
    fun catalog_has_over_2200_items_and_matches_all_creative_and_news_elements() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 2200+ stickers, got ${all.size}", all.size >= 2200)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        val checks = listOf(
            "arrow pointer direction" to AnimatedStickerKind.ARROW_POINTER,
            "doodle scribble sketch" to AnimatedStickerKind.DOODLE_SCRIBBLE,
            "censored blur block" to AnimatedStickerKind.CENSORED_BAR,
            "reaction emoji expression" to AnimatedStickerKind.REACTION_EMOJI,
            "symbol badge icon" to AnimatedStickerKind.SYMBOL_BADGE,
            "countdown timer 321" to AnimatedStickerKind.COUNTDOWN_TIMER,
            "celebration party confetti" to AnimatedStickerKind.CELEBRATION_CONFETTI,
            "glitch vhs rgb distortion" to AnimatedStickerKind.GLITCH_VFX,
            "light flare spotlight glow" to AnimatedStickerKind.LIGHT_FLARE,
            "weird sound mysterious noise" to AnimatedStickerKind.WEIRD_SOUND_SFX,
            "ওয়াজ মাহফিলে হুজুর বক্তব্য দিয়েছেন" to AnimatedStickerKind.HUZUR_SCHOLAR,
            "রাতে বাড়িতে চোর ও ডাকাত হানা" to AnimatedStickerKind.THIEF_MASKED,
            "সন্ত্রাসী কর্মকাণ্ড চাঁদাবাজি ও টেন্ডারবাজি" to AnimatedStickerKind.TERROR_DANGER,
            "স্টুডিওতে নিউজ প্রেজেন্টার সংবাদ পাঠ করছেন" to AnimatedStickerKind.NEWS_PRESENTER,
            "সীমান্তে সেনাবাহিনী মোতায়েন করা হয়েছে" to AnimatedStickerKind.ARMY_TANK,
            "সমুদ্রে নৌবাহিনী যুদ্ধজাহাজ টহল" to AnimatedStickerKind.NAVY_WARSHIP,
            "আকাশ থেকে ড্রোন হামলা চালানো হয়েছে" to AnimatedStickerKind.DRONE_STRIKE,
            "রাতের অন্ধকারে ভুত দেখা গেছে" to AnimatedStickerKind.GHOST_SPOOKY,
            "অসহায়দের মাঝে দান কর্মসূচি শুরু" to AnimatedStickerKind.CHARITY_DONATE,
            "সরকারি জরুরি ঘোষণা প্রকাশ" to AnimatedStickerKind.ANNOUNCEMENT_HORN,
            "অবৈধ দখল উচ্ছেদ অভিযান" to AnimatedStickerKind.OCCUPATION_FLAG,
            "প্রতিদিন মাস ও বছর হিসাব" to AnimatedStickerKind.CALENDAR_YEAR,
            "টাইম মেশিন দিয়ে অতীতে যাত্রা" to AnimatedStickerKind.TIME_MACHINE,
            "মেশিন লার্নিং ও নিউরাল নেটওয়ার্ক" to AnimatedStickerKind.ML_NEURAL_NET
        )
        checks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }
    }

    @Test
    fun documentary_mode_has_2330_plus_catalog_negation_callout_and_doc_subtitle() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 2300+ stickers, got ${all.size}", all.size >= 2300)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        val docChecks = listOf(
            "বান্দরবান রুমা সীমান্ত ম্যাপ ও মানচিত্র রুট" to AnimatedStickerKind.MAP_PIN_ROUTE,
            "দীর্ঘ সময় অপেক্ষা বালিঘড়ি" to AnimatedStickerKind.HOURGLASS_SAND,
            "সুষ্ঠু তদন্ত ও ন্যায়বিচার দাবি" to AnimatedStickerKind.JUSTICE_SCALE,
            "নাকচ ও বাতিল ঘোষণা" to AnimatedStickerKind.STAMP_REJECT_X,
            "সীমান্ত সড়ক নির্মাণ প্রকল্পের কাজ" to AnimatedStickerKind.ROAD_EXCAVATOR,
            "রাষ্ট্রীয় মর্যাদায় পতাকা সালাম" to AnimatedStickerKind.SUMMIT_FLAG,
            "সশস্ত্র টহল ও কমান্ডো অভিযান" to AnimatedStickerKind.SOLDIER_PATROL,
            "অতর্কিত হামলা ছিল পূর্বপরিকল্পিত" to AnimatedStickerKind.AMBUSH_RADAR,
            "শহীদদের আত্মত্যাগ স্মরণে শ্রদ্ধা" to AnimatedStickerKind.MEMORIAL_STARS,
            "জনমত ও দর্শক মন্তব্য" to AnimatedStickerKind.COMMENT_ENGAGE
        )
        docChecks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }

        assertTrue(OfflineStoryboardEngine.detectNegation("হামলাকারীর পরিচয় এখনো জানা যায়নি"))
        assertFalse(OfflineStoryboardEngine.detectNegation("সীমান্তে সেনাবাহিনী ও বিজিবি টহল জোরদার করেছে"))

        val docCues = listOf(
            SubtitleCue(index = 1, startMs = 0L, endMs = 3000L, text = "হামলাকারীর পরিচয় এখনো জানা যায়নি"),
            SubtitleCue(index = 2, startMs = 3000L, endMs = 6000L, text = "বান্দরবান সীমান্তে সশস্ত্র টহল ও ম্যাপ রুট বিশ্লেষণ")
        )
        val board = OfflineStoryboardEngine.generateStoryboard(
            cues = docCues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT),
            documentaryMode = true
        )
        assertTrue(board.stickers.isNotEmpty())
        assertTrue(board.stickers.any { it.isNegated })
        assertTrue(board.stickers.any { it.calloutBadge.isNotBlank() })

        val docStyle = SubtitlePresetStyle.DOC_WORD_BOX
        assertEquals(0xFFFACC15L, docStyle.defaultHighlightArgb)
        assertEquals(0xFF0A0D14L, docStyle.defaultStrokeArgb)
    }

    @Test
    fun motionGraphics_pacing_and_antiRepeat_prevent_long_static_visuals() {
        val longScript = """
            1
            00:00:00,000 --> 00:00:12,000
            বাংলাদেশের বাজারে নিত্যপণ্যের দাম ও শেয়ার বাজার নিয়ে অর্থনীতিবিদদের নতুন বিশ্লেষণ ও সতর্কবার্তা।

            2
            00:00:12,000 --> 00:00:24,000
            সীমান্তে নিরাপত্তা বাহিনীর টহল, স্যাটেলাইট পর্যবেক্ষণ এবং প্রযুক্তিগত আধুনিকায়নের ফলে অপরাধ দমন সহজ হয়েছে।
        """.trimIndent()
        val cues = SrtParser.parse(longScript)
        val board = OfflineStoryboardEngine.generateStoryboard(
            cues = cues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT, NewsTransition.ZOOM_CUT),
            documentaryMode = false
        )

        // Two 12-second cues (24s total) must subdivide into >= 12 crisp ~1.75s beats (no long static hold)
        assertTrue("Expected >= 12 beats for 24s script, got ${board.sceneClips.size}", board.sceneClips.size >= 12)
        assertTrue("No scene should exceed 2500ms on long cues", board.sceneClips.all { it.durationMs <= 2500L })

        // Zero consecutive repeats for backgrounds and transitions
        assertEquals(0, board.sceneClips.zipWithNext().count { (a, b) -> a.sceneThemeId == b.sceneThemeId })
        assertEquals(0, board.sceneClips.zipWithNext().count { (a, b) -> a.transitionOut == b.transitionOut })

        // Motion Graphics Photo Cards must populate primary slots with varied card styles
        val primaryCards = board.stickers.filter { it.motionCardStyle != MotionCardStyle.NONE }
        assertTrue("Expected primary Motion Graphics Photo Cards on every beat", primaryCards.size >= board.sceneClips.size)
        assertTrue(primaryCards.all { it.cardSubtext.isNotBlank() && it.calloutBadge.isNotBlank() })
        assertEquals(0, primaryCards.zipWithNext().count { (a, b) -> a.motionCardStyle == b.motionCardStyle })
    }

    @Test
    fun explainer_elements_and_auto_sfx_match_documentary_and_tutorial_scripts() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 2450+ stickers with Explainer pack, got ${all.size}", all.size >= 2450)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        val explainerChecks = listOf(
            "canva website browser search url" to AnimatedStickerKind.BROWSER_SEARCH_BAR,
            "digital business card qr scan" to AnimatedStickerKind.QR_SCAN_CARD,
            "বৈশিষ্ট্য তালিকা ও চেকলিস্ট টিপস" to AnimatedStickerKind.CHECKLIST_PILLS,
            "প্রথম ধাপ নম্বর পয়েন্ট শুরু" to AnimatedStickerKind.STEP_NUMBER_BADGE,
            "gpu matrix compute counter" to AnimatedStickerKind.GRID_MATRIX_COUNTER,
            "spacex nvidia orbit solar beam" to AnimatedStickerKind.ORBIT_SATELLITE_BEAM,
            "supercomputer data center server rack" to AnimatedStickerKind.SERVER_RACK_STREAM,
            "pairdrop wireless file transfer share" to AnimatedStickerKind.FILE_TRANSFER_LINK,
            "iloveimg photo crop resize design" to AnimatedStickerKind.IMAGE_RESIZE_FRAME,
            "verified fcc approved free pdf" to AnimatedStickerKind.VERIFY_APPROVAL_STAMP,
            "সত্য বনাম মিথ্যা তুলনা পার্থক্য" to AnimatedStickerKind.PROS_COMPARISON_ROW,
            "save bookmark follow share video" to AnimatedStickerKind.FOLLOW_SUBSCRIBE_PILL
        )
        explainerChecks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }

        // All 6 procedural SFX kinds must synthesize crisp non-silent PCM audio
        val activeSfxKinds = listOf(
            AutoSfxKind.WHOOSH_SWIPE,
            AutoSfxKind.POP_BUBBLE,
            AutoSfxKind.TECH_CHIME,
            AutoSfxKind.ALERT_BUZZ,
            AutoSfxKind.DATA_TICK,
            AutoSfxKind.IMPACT_BOOM
        )
        activeSfxKinds.forEach { kind ->
            val pcm = ProceduralBgmSynth.generateSfxPcm(kind)
            assertTrue("SFX $kind should have > 2000 samples", pcm.size > 2000)
            assertTrue("SFX $kind must be non-silent", pcm.any { abs(it.toInt()) > 500 })
        }

        // Storyboard + Auto SFX events should cover varied contextual sounds
        val script = """
            00:00 - 00:03 প্রথমে ওয়েবসাইট ও ব্রাউজার সার্চ করে ক্যানভা খুলুন
            00:03 - 00:06 কিউআর কোড সহ ডিজিটাল কার্ড ও স্পেসএক্স কক্ষপথ স্যাটেলাইট এআই
            00:06 - 00:09 ভুল বনাম সঠিক তুলনা এবং ফ্রি পিডিএফ ভেরিফায়েড অনুমোদন
        """.trimIndent()
        val cues = OfflineStoryboardEngine.parseScriptToTimedCues(script)
        val board = OfflineStoryboardEngine.generateStoryboard(
            cues = cues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE, NewsTransition.SLIDE_LEFT),
            documentaryMode = true
        )
        val project = NewsProject(
            clips = board.sceneClips,
            animatedStickers = board.stickers,
            audio = AudioConfig(sfxOnTransitions = true)
        )
        val sfxEvents = AudioMixEncoder.computeContextualSfxEvents(project)
        assertTrue("Expected contextual SFX events across clips & stickers", sfxEvents.size >= board.sceneClips.size)
        assertTrue("Expected varied SFX kinds beyond plain whoosh", sfxEvents.map { it.kind }.distinct().size >= 2)
    }

    @Test
    fun geopolitics_newsroom_pack_adds_1200_plus_elements_and_matches_reference_scripts() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 3700+ total stickers with 1200+ new pack, got ${all.size}", all.size >= 3700)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        val refChecks = listOf(
            "বাংলাদেশের আকাশসীমায় ৯টি চালকবিহীন ড্রোন বহর" to AnimatedStickerKind.DRONE_BORDER_FLEET,
            "বাংলাদেশ পশ্চিম সীমানা বর্ডারলাইন মানচিত্র" to AnimatedStickerKind.BORDER_COUNTRY_MAP,
            "এয়ার ডিফেন্স রাডারে ধরা পড়ে সন্দেহজনক সংকেত" to AnimatedStickerKind.DEFENSE_SWEEP_RADAR,
            "ভোর থেকে দুপুর পর্যন্ত আকাশপথ সময়রেখা" to AnimatedStickerKind.DAWN_TO_NOON_ARC,
            "বিশ্লেষকের চিন্তা ও প্রশ্নবোধক কেন ঘটলো" to AnimatedStickerKind.THOUGHT_QUESTION_MAN,
            "আতশকাঁচ দিয়ে অনুসন্ধান ও যাচাই-বাছাই চলছে" to AnimatedStickerKind.MAGNIFY_INSPECT,
            "আইএসপিআর প্রতিবেদন তথ্যকার্ড ও জানা যায়নি" to AnimatedStickerKind.INFO_STAMP_TABLE,
            "আকাশ প্রতিরক্ষা নিরাপত্তা মিটার ও সুরক্ষা বলয়" to AnimatedStickerKind.SECURITY_GAUGE_DOME,
            "শান্তির পায়রা ও কূটনীতি সংঘাত নয় বন্ধুত্ব" to AnimatedStickerKind.PEACE_DIPLOMACY,
            "দেশের সার্বভৌমত্ব প্রশ্নে কোনো আপস নয়" to AnimatedStickerKind.URGENT_QUESTION_BANNER,
            "সংবাদপত্র কাটিং ও পাহাড় অশান্ত শিরোনাম" to AnimatedStickerKind.NEWS_CLIPPING_3D,
            "দুই দেশের ভূরাজনীতি মুখোমুখি দ্বিপাক্ষিক সমীকরণ" to AnimatedStickerKind.SPLIT_BORDER_FACEOFF
        )
        refChecks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }
    }

    @Test
    fun multigenre_roast_funny_informative_pack_over_5300_and_auto_style_engine() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 5300+ total stickers with 1500+ new pack, got ${all.size}", all.size >= 5300)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        val newKindChecks = listOf(
            "আজকের তীব্র রোস্ট এবং খোঁচা ও কটাক্ষ" to AnimatedStickerKind.ROAST_FIRE_MIC,
            "শকড সারপ্রাইজ ও মাইন্ড ব্লোন অবাক" to AnimatedStickerKind.MEME_SHOCK_EYES,
            "ফানি হাসি হাহা ও মিম কৌতুক" to AnimatedStickerKind.LAUGH_LOL_BURST,
            "ক্লাউন জোকার ও ভাওতাবাজি এক্সপোজ" to AnimatedStickerKind.CLOWN_EXPOSE_BADGE,
            "সাবাস বাহবা সার্কাজম তাচ্ছিল্য তালি" to AnimatedStickerKind.SARCASM_EYEROLL,
            "ভুয়া দাবি চাপাবাজি ও ধাপ্পাবাজি মিথ্যাচার" to AnimatedStickerKind.CAP_LIE_DETECTOR,
            "কাইনেটিক মেগা টেক্সট ও পাঞ্চলাইন স্ল্যাম" to AnimatedStickerKind.MEGA_TEXT_SLAM,
            "গুরুত্বপূর্ণ উক্তি ও উদ্ধৃতি ভাইরাল উক্তি" to AnimatedStickerKind.QUOTE_CALLOUT_BOX,
            "হিসাব কার্ড ও কোটি পরিসংখ্যান শতাংশ পপ" to AnimatedStickerKind.NUMBER_STAT_POP,
            "চ্যাম্পিয়ন স্বর্ণপদক বীরত্ব ও সাফল্যগাথা" to AnimatedStickerKind.SPOTLIGHT_TROPHY,
            "প্লট টুইস্ট বিশ্বাসঘাতকতা ও মন ভাঙা আক্ষেপ" to AnimatedStickerKind.BROKEN_HEART_DRAMA,
            "২০০ আইকিউ মগজ ও বুদ্ধিমত্তা অবাক তথ্য" to AnimatedStickerKind.BRAIN_GENIUS_GLOW
        )
        newKindChecks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }

        // Script-adaptive genre detection
        assertEquals(
            AutoContentStyle.ROASTING_NEWS,
            OfflineStoryboardEngine.detectContentStyle("ভণ্ডামি ও চাপাবাজি নিয়ে আজকের তীব্র রোস্টিং এবং মুখোশ উন্মোচন")
        )
        assertEquals(
            AutoContentStyle.FUNNY_MEME,
            OfflineStoryboardEngine.detectContentStyle("ফানি মিম প্র্যাঙ্ক ও হাহা কৌতুক দেখে দর্শক হাসিতে লুটোপুটি")
        )
        assertEquals(
            AutoContentStyle.INFORMATIVE,
            OfflineStoryboardEngine.detectContentStyle("জানেন কি অজানা তথ্য ও বিজ্ঞান গবেষণা অনুযায়ী পরিসংখ্যান")
        )
        assertEquals(
            AutoContentStyle.DOCUMENTARY,
            OfflineStoryboardEngine.detectContentStyle("সীমান্তে অতর্কিত হামলা ও রাষ্ট্রীয় মর্যাদায় তদন্ত ডকুমেন্টারি")
        )

        // End-to-end adaptive storyboard generation for Roasting News
        val roastCues = listOf(
            SubtitleCue(index = 1, startMs = 0L, endMs = 3000L, text = "নেতার চাপাবাজি ও ভাওতাবাজি রোস্ট করে মুখোশ উন্মোচন"),
            SubtitleCue(index = 2, startMs = 3000L, endMs = 6000L, text = "ভুয়া দাবি ও মিথ্যাচার ধরে ফেলল লাই ডিটেক্টর")
        )
        val roastBoard = OfflineStoryboardEngine.generateStoryboard(
            cues = roastCues,
            transitionCycle = listOf(NewsTransition.GLITCH_SCAN, NewsTransition.ZOOM_CUT),
            contentStyle = AutoContentStyle.AUTO_DETECT
        )
        assertEquals(AutoContentStyle.ROASTING_NEWS, roastBoard.detectedStyle)
        assertEquals(SubtitlePresetStyle.ROAST_CRIMSON, roastBoard.recommendedSubPreset)
        assertTrue(roastBoard.textOverlays.isNotEmpty())
        assertTrue(roastBoard.stickers.any { it.motionCardStyle == MotionCardStyle.ROAST_MEME_CARD })

        // End-to-end adaptive storyboard generation for Funny/Meme
        val funnyCues = listOf(
            SubtitleCue(index = 1, startMs = 0L, endMs = 3000L, text = "এই ফানি মিম ও হাসির প্র্যাঙ্ক দেখে সবাই অবাক")
        )
        val funnyBoard = OfflineStoryboardEngine.generateStoryboard(
            cues = funnyCues,
            transitionCycle = listOf(NewsTransition.FLASH_WHITE),
            contentStyle = AutoContentStyle.AUTO_DETECT
        )
        assertEquals(AutoContentStyle.FUNNY_MEME, funnyBoard.detectedStyle)
        assertEquals(SubtitlePresetStyle.MEME_IMPACT, funnyBoard.recommendedSubPreset)
        assertTrue(funnyBoard.stickers.any { it.motionCardStyle == MotionCardStyle.COMIC_POP_CARD })
    }

    @Test
    fun motion2d_pack_adds_2000_plus_elements_and_12_motion_physics() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 7400+ total stickers with 2000+ 2D motion pack, got ${all.size}", all.size >= 7400)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)
        assertTrue("Expected >= 12 StickerMotion physics modes", StickerMotion.entries.size >= 12)

        val motion2dChecks = listOf(
            "ঘূর্ণায়মান বৃত্ত নিয়ন রিং পালস" to AnimatedStickerKind.NEON_RING_PULSE,
            "শতাংশ মিটার প্রোগ্রেস বার লোডিং" to AnimatedStickerKind.LOADING_PROGRESS_BAR,
            "নোটিফিকেশন বেল ঘণ্টা বাজানো" to AnimatedStickerKind.SUBSCRIBE_BELL_SWING,
            "সমর্থন লাইক বাটন থাম্বস আপ" to AnimatedStickerKind.THUMBS_UP_POP,
            "জিপিএস পিন ড্রপ অবস্থান চিহ্ন" to AnimatedStickerKind.PIN_DROP_MAP,
            "ভাইরাল টান চুম্বক আকর্ষণ ম্যাগনেট" to AnimatedStickerKind.MAGNET_VIRAL_PULL,
            "ঘূর্ণায়মান কিউব নিউজ কিউব স্টুডিও" to AnimatedStickerKind.BREAKING_TICKER_CUBE,
            "দ্রুত টাইমার স্টপওয়াচ সময়ের হিসাব" to AnimatedStickerKind.STOPWATCH_CHRONO,
            "অডিও বিট সাউন্ড ওয়েভ ইকুয়ালাইজার" to AnimatedStickerKind.WAVE_EQUALIZER_3D,
            "কক্ষপথ ভ্রমণ মহাকাশ লুপ রকেট অরবিট" to AnimatedStickerKind.ROCKET_ORBIT_LOOP,
            "তারকা আলো ঝিলিক স্পার্কেল" to AnimatedStickerKind.MAGIC_SPARKLE_STAR,
            "সফল যাচাই সম্পন্ন টিক চিহ্ন" to AnimatedStickerKind.CHECKMARK_SUCCESS_DRAW,
            "প্রচার হ্যান্ডমাইক মেগাফোন ঘোষণা" to AnimatedStickerKind.MEGAPHONE_BLAST_WAVES,
            "টাকার স্তূপ আয় উন্নতি মুদ্রা বৃদ্ধি" to AnimatedStickerKind.COIN_STACK_GROW,
            "মঞ্চ আলো স্পটলাইট রশ্মি স্টেজ লাইট" to AnimatedStickerKind.SPOTLIGHT_STAGE_BEAM,
            "সংযোগ গ্রাফ শেয়ার জাল নেটওয়ার্ক নোড" to AnimatedStickerKind.SOCIAL_SHARE_NETWORK
        )
        motion2dChecks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }

        val bgIds = all.filter { it.category == StickerCategory.BACKGROUNDS }.map { it.sceneBgTheme }.toSet()
        assertTrue("BG_MOTION_PRISM_2D" in bgIds)
        assertTrue("BG_WAVE_GRADIENT_2D" in bgIds)
        assertTrue("BG_KINETIC_STRIPES_2D" in bgIds)
        assertTrue("BG_PARTICLE_STARFIELD_2D" in bgIds)
        assertTrue("BG_DUOTONE_STUDIO_2D" in bgIds)
    }

    @Test
    fun premium_pack_adds_3000_plus_elements_and_new_features() {
        val all = StickerCatalogRegistry.allEntries
        assertTrue("Expected 10500+ total stickers with 3000+ premium pack, got ${all.size}", all.size >= 10_500)
        assertEquals("Duplicate catalog IDs found", all.size, all.map { it.id }.distinct().size)

        assertTrue("Expected >= 11 MotionCardStyle options", MotionCardStyle.entries.size >= 11)
        assertTrue(MotionCardStyle.LUXURY_GOLD_CARD in MotionCardStyle.entries)
        assertTrue(MotionCardStyle.NEON_GLASS_HOLO in MotionCardStyle.entries)

        val premiumChecks = listOf(
            "vip crown gold crown royal premium" to AnimatedStickerKind.GOLD_CROWN_VIP,
            "clapperboard cinema slate film cut" to AnimatedStickerKind.CINEMA_CLAPPER_SLATE,
            "live stream on air live broadcast" to AnimatedStickerKind.LIVE_STREAM_PULSE,
            "wireframe globe 3d world hologram earth" to AnimatedStickerKind.HOLO_GLOBE_WIRE,
            "dna helix genetics biotech" to AnimatedStickerKind.DNA_HELIX_SCIENCE,
            "cyber vault security padlock encryption" to AnimatedStickerKind.CYBER_LOCK_VAULT,
            "vinyl record music disc turntable" to AnimatedStickerKind.AUDIO_VINYL_SPIN,
            "podcast mic condenser mic studio voice" to AnimatedStickerKind.PODCAST_STUDIO_MIC,
            "gold medal honor ribbon merit badge" to AnimatedStickerKind.MEDAL_RIBBON_HONOR,
            "doppler radar cyclone track weather map" to AnimatedStickerKind.WEATHER_RADAR_DOPPLER,
            "diamond gem luxury jewel high value" to AnimatedStickerKind.CRYPTO_DIAMOND_GEM,
            "milestone arc history curve era timeline" to AnimatedStickerKind.TIMELINE_MILESTONE_ARC
        )
        premiumChecks.forEach { (sentence, expectedKind) ->
            val matched = OfflineStoryboardEngine.matchStickersForText(sentence)
            assertTrue("Expected $expectedKind for '$sentence', got $matched", expectedKind in matched)
        }

        val bgIds = all.filter { it.category == StickerCategory.BACKGROUNDS }.map { it.sceneBgTheme }.toSet()
        assertTrue("BG_LUXURY_GOLD_OBSIDIAN" in bgIds)
        assertTrue("BG_HOLO_CYBER_AURORA" in bgIds)
        assertTrue("BG_CINEMA_NOIR_SPOTLIGHT" in bgIds)
        assertTrue("BG_PODCAST_STUDIO_NEON" in bgIds)
        assertTrue("BG_DOC_ARCHIVE_ROYAL" in bgIds)

        val defaultProj = NewsProject()
        assertFalse(defaultProj.showProgressBar)
        val enabledProj = defaultProj.copy(showProgressBar = true)
        assertTrue(enabledProj.showProgressBar)
    }
}
