package com.example.model

object NewsTemplateCatalog {

    val templates: List<NewsTemplate> = listOf(
        NewsTemplate(
            id = "breaking_24",
            name = "Breaking News 24",
            category = "Breaking",
            description = "High-urgency crimson lower-third, flashing cuts & live ticker.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFFE11D48L,
            accentColorHex = 0xFFF59E0BL,
            lowerThirdStyle = LowerThirdStyle.BREAKING_BAR,
            defaultBadgeLabel = "BREAKING",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.FLASH_PULSE,
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.PAN_RIGHT,
                PhotoMotionPreset.ZOOM_OUT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.FLASH_WHITE,
                NewsTransition.WIPE_BAR,
                NewsTransition.SLIDE_LEFT,
                NewsTransition.ZOOM_CUT
            ),
            defaultClipDurationMs = 3800L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "BREAKING: MAJOR POLICY ANNOUNCEMENT SPARKS NATIONWIDE RESPONSE",
            sampleTicker = "LIVE UPDATES FROM THE CAPITAL • OFFICIAL BRIEFING UNDERWAY • FULL REPORT COMING UP • ",
            defaultBgmPresetId = "urgent_pulse"
        ),
        NewsTemplate(
            id = "prime_time",
            name = "Prime Time Desk",
            category = "Bulletin",
            description = "Authoritative navy & gold studio layout with Ken Burns motion.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFF1D4ED8L,
            accentColorHex = 0xFFFBBF24L,
            lowerThirdStyle = LowerThirdStyle.DUAL_DECK,
            defaultBadgeLabel = "PRIME TIME",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.PAN_LEFT,
                PhotoMotionPreset.DIAG_SWEEP,
                PhotoMotionPreset.ZOOM_OUT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.CROSSFADE,
                NewsTransition.SLIDE_LEFT,
                NewsTransition.CROSSFADE,
                NewsTransition.WIPE_BAR
            ),
            defaultClipDurationMs = 4500L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "PRIME REPORT: KEY TAKEAWAYS FROM TODAY'S ECONOMIC SUMMIT",
            sampleTicker = "EVENING BULLETIN • EXPERTS ANALYZE NEW INFRASTRUCTURE ROADMAP • ",
            defaultBgmPresetId = "studio_ambient"
        ),
        NewsTemplate(
            id = "reels_flash",
            name = "Reels Flash News",
            category = "Vertical 9:16",
            description = "Fast vertical news reel for YouTube Shorts, Reels & TikTok.",
            aspectRatio = AspectRatioOption.RATIO_9_16,
            primaryColorHex = 0xFFDC2626L,
            accentColorHex = 0xFFFFFFFFL,
            lowerThirdStyle = LowerThirdStyle.BOLD_BANNER,
            defaultBadgeLabel = "NEWS REEL",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.POP_PUNCH,
                PhotoMotionPreset.FLASH_PULSE,
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.HEARTBEAT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.ZOOM_CUT,
                NewsTransition.FLASH_WHITE,
                NewsTransition.SLIDE_LEFT,
                NewsTransition.GLITCH_SCAN
            ),
            defaultClipDurationMs = 3000L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "60-SECOND UPDATE: WHAT CHANGED OVERNIGHT?",
            sampleTicker = "SWIPE FOR MORE HEADLINES • DAILY VERTICAL NEWS BRIEF • ",
            defaultBgmPresetId = "urgent_pulse"
        ),
        NewsTemplate(
            id = "morning_express",
            name = "Morning Express",
            category = "Bulletin",
            description = "Clean amber & slate morning briefing with smooth pans.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFFD97706L,
            accentColorHex = 0xFF38BDF8L,
            lowerThirdStyle = LowerThirdStyle.MINIMAL_GLASS,
            defaultBadgeLabel = "MORNING",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.PAN_RIGHT,
                PhotoMotionPreset.ZOOM_OUT,
                PhotoMotionPreset.TILT_DRIFT,
                PhotoMotionPreset.PAN_LEFT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.CROSSFADE,
                NewsTransition.SLIDE_RIGHT,
                NewsTransition.CROSSFADE,
                NewsTransition.WIPE_BAR
            ),
            defaultClipDurationMs = 4200L,
            defaultFilter = NewsFilter.NONE,
            sampleHeadline = "MORNING BRIEFING: TOP 5 STORIES YOU NEED TODAY",
            sampleTicker = "GOOD MORNING • TRAFFIC, MARKET & WEATHER UPDATES • ",
            defaultBgmPresetId = "morning_synth"
        ),
        NewsTemplate(
            id = "tech_economy",
            name = "Tech & Economy",
            category = "Business",
            description = "Electric cyan & obsidian desk built for markets and startups.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFF0891B2L,
            accentColorHex = 0xFF22D3EEL,
            lowerThirdStyle = LowerThirdStyle.MINIMAL_GLASS,
            defaultBadgeLabel = "MARKETS",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.DIAG_SWEEP,
                PhotoMotionPreset.PAN_LEFT,
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.TILT_DRIFT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.WIPE_BAR,
                NewsTransition.GLITCH_SCAN,
                NewsTransition.CROSSFADE,
                NewsTransition.SLIDE_LEFT
            ),
            defaultClipDurationMs = 4000L,
            defaultFilter = NewsFilter.COOL_TECH,
            sampleHeadline = "MARKET WATCH: TECH SECTOR SURGES ON NEW AI HARDWARE ROLLOUT",
            sampleTicker = "INDEX UP +2.4% • DIGITAL INFRASTRUCTURE INVESTMENT REPORT • ",
            defaultBgmPresetId = "studio_ambient"
        ),
        NewsTemplate(
            id = "investigative_doc",
            name = "Investigative Doc",
            category = "Documentary",
            description = "Cinematic deep slate look with slow zoom & dip-to-black cuts.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFF334155L,
            accentColorHex = 0xFFF59E0BL,
            lowerThirdStyle = LowerThirdStyle.DOCUMENTARY_SLATE,
            defaultBadgeLabel = "EXCLUSIVE",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.ZOOM_OUT,
                PhotoMotionPreset.TILT_DRIFT,
                PhotoMotionPreset.PAN_RIGHT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.DIP_BLACK,
                NewsTransition.CROSSFADE,
                NewsTransition.DIP_BLACK,
                NewsTransition.CROSSFADE
            ),
            defaultClipDurationMs = 5200L,
            defaultFilter = NewsFilter.CINEMA_DRAMA,
            sampleHeadline = "SPECIAL INVESTIGATION: INSIDE THE SUPPLY CHAIN AUDIT",
            sampleTicker = "DOCUMENTARY DESK • FIELD VERIFIED FOOTAGE & DOCUMENTS • ",
            defaultBgmPresetId = "studio_ambient"
        ),
        NewsTemplate(
            id = "shorts_daily",
            name = "Shorts Daily Brief",
            category = "Vertical 9:16",
            description = "Crisp vertical slate with punchy cyan headlines & ticker.",
            aspectRatio = AspectRatioOption.RATIO_9_16,
            primaryColorHex = 0xFF0284C7L,
            accentColorHex = 0xFFFACC15L,
            lowerThirdStyle = LowerThirdStyle.DUAL_DECK,
            defaultBadgeLabel = "DAILY BRIEF",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.PAN_RIGHT,
                PhotoMotionPreset.POP_PUNCH,
                PhotoMotionPreset.PAN_LEFT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.SLIDE_LEFT,
                NewsTransition.ZOOM_CUT,
                NewsTransition.FLASH_WHITE,
                NewsTransition.WIPE_BAR
            ),
            defaultClipDurationMs = 3200L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "KEY FACTS EXPLAINED IN UNDER ONE MINUTE",
            sampleTicker = "QUICK EXPLAINER • VERIFIED DATA & VISUAL SUMMARY • ",
            defaultBgmPresetId = "morning_synth"
        ),
        NewsTemplate(
            id = "sports_desk",
            name = "Sports Desk Live",
            category = "Sports",
            description = "High-energy emerald & charcoal with shutter transitions.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFF059669L,
            accentColorHex = 0xFFA3E635L,
            lowerThirdStyle = LowerThirdStyle.BOLD_BANNER,
            defaultBadgeLabel = "SPORTS",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.POP_PUNCH,
                PhotoMotionPreset.HEARTBEAT,
                PhotoMotionPreset.FLASH_PULSE,
                PhotoMotionPreset.PAN_RIGHT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.SHUTTER_BLIND,
                NewsTransition.ZOOM_CUT,
                NewsTransition.FLASH_WHITE,
                NewsTransition.SLIDE_LEFT
            ),
            defaultClipDurationMs = 3400L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "MATCHDAY REPORT: DRAMATIC FINAL QUARTER SEALS VICTORY",
            sampleTicker = "POST-MATCH ANALYSIS • PLAYER STATS & HIGHLIGHTS • ",
            defaultBgmPresetId = "urgent_pulse"
        ),
        NewsTemplate(
            id = "global_square",
            name = "Global Headlines",
            category = "Square 1:1",
            description = "Social feed 1:1 square frame with bold crimson world ticker.",
            aspectRatio = AspectRatioOption.RATIO_1_1,
            primaryColorHex = 0xFFB91C1CL,
            accentColorHex = 0xFF38BDF8L,
            lowerThirdStyle = LowerThirdStyle.BREAKING_BAR,
            defaultBadgeLabel = "WORLD",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.PAN_LEFT,
                PhotoMotionPreset.ZOOM_OUT,
                PhotoMotionPreset.DIAG_SWEEP
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.CROSSFADE,
                NewsTransition.WIPE_BAR,
                NewsTransition.SLIDE_LEFT,
                NewsTransition.FLASH_WHITE
            ),
            defaultClipDurationMs = 4000L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "WORLD DESK: REGIONAL LEADERS MEET FOR CLIMATE ACCORD",
            sampleTicker = "INTERNATIONAL BUREAU • JOINT STATEMENT EXPECTED TODAY • ",
            defaultBgmPresetId = "studio_ambient"
        ),
        NewsTemplate(
            id = "civic_alert",
            name = "Civic & Weather Alert",
            category = "Alert",
            description = "High-contrast amber warning deck for weather & civic notices.",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            primaryColorHex = 0xFFD97706L,
            accentColorHex = 0xFFEF4444L,
            lowerThirdStyle = LowerThirdStyle.BOLD_BANNER,
            defaultBadgeLabel = "ALERT",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.FLASH_PULSE,
                PhotoMotionPreset.HEARTBEAT,
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.ZOOM_OUT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.FLASH_WHITE,
                NewsTransition.WIPE_BAR,
                NewsTransition.SHUTTER_BLIND,
                NewsTransition.CROSSFADE
            ),
            defaultClipDurationMs = 3600L,
            defaultFilter = NewsFilter.BROADCAST_CRISP,
            sampleHeadline = "WEATHER ADVISORY: COASTAL DISTRICTS PREPARE FOR HEAVY RAIN",
            sampleTicker = "CIVIC SAFETY BULLETIN • FOLLOW LOCAL TRANSIT ADVISORIES • ",
            defaultBgmPresetId = "urgent_pulse"
        ),
        NewsTemplate(
            id = "viral_news_cut",
            name = "Viral News Cut",
            category = "Vertical 9:16",
            description = "Fast kinetic vertical cut with signal glitch & bold caption bar.",
            aspectRatio = AspectRatioOption.RATIO_9_16,
            primaryColorHex = 0xFFE11D48L,
            accentColorHex = 0xFF22D3EEL,
            lowerThirdStyle = LowerThirdStyle.TICKER_ONLY,
            defaultBadgeLabel = "TRENDING",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.FLASH_PULSE,
                PhotoMotionPreset.POP_PUNCH,
                PhotoMotionPreset.DIAG_SWEEP,
                PhotoMotionPreset.HEARTBEAT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.GLITCH_SCAN,
                NewsTransition.ZOOM_CUT,
                NewsTransition.FLASH_WHITE,
                NewsTransition.SHUTTER_BLIND
            ),
            defaultClipDurationMs = 2800L,
            defaultFilter = NewsFilter.CINEMA_DRAMA,
            sampleHeadline = "VIRAL UPDATE: WHY EVERYONE IS TALKING ABOUT THIS PHOTO",
            sampleTicker = "TRENDING NOW • VERIFIED CONTEXT & TIMELINE • ",
            defaultBgmPresetId = "urgent_pulse"
        ),
        NewsTemplate(
            id = "editorial_archive",
            name = "Editorial Archive",
            category = "Square 1:1",
            description = "Warm documentary square frame for newspaper deep-dives.",
            aspectRatio = AspectRatioOption.RATIO_1_1,
            primaryColorHex = 0xFF7C2D12L,
            accentColorHex = 0xFFFBBF24L,
            lowerThirdStyle = LowerThirdStyle.DOCUMENTARY_SLATE,
            defaultBadgeLabel = "EDITORIAL",
            defaultMotionCycle = listOf(
                PhotoMotionPreset.ZOOM_OUT,
                PhotoMotionPreset.TILT_DRIFT,
                PhotoMotionPreset.ZOOM_IN,
                PhotoMotionPreset.PAN_RIGHT
            ),
            defaultTransitionCycle = listOf(
                NewsTransition.CROSSFADE,
                NewsTransition.DIP_BLACK,
                NewsTransition.CROSSFADE,
                NewsTransition.SLIDE_RIGHT
            ),
            defaultClipDurationMs = 4600L,
            defaultFilter = NewsFilter.WARM_ARCHIVE,
            sampleHeadline = "EDITORIAL FEATURE: FROM PRINT HEADLINES TO SCREEN",
            sampleTicker = "WEEKEND EDITION • LONGFORM VISUAL JOURNALISM • ",
            defaultBgmPresetId = "morning_synth"
        )
    )

    fun getById(id: String): NewsTemplate =
        templates.firstOrNull { it.id == id } ?: templates.first()
}
