package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudioSettings
import com.example.engine.AnimatedStickerCanvasRenderer
import com.example.model.AnimatedStickerItem
import com.example.model.AnimatedStickerKind
import com.example.model.AutoContentStyle
import com.example.model.AutoSfxKind
import com.example.model.MotionCardStyle
import com.example.model.NewsProject
import com.example.model.StickerBadgeStyle
import com.example.model.StickerCatalogEntry
import com.example.model.StickerCatalogRegistry
import com.example.model.StickerCategory
import com.example.model.StickerMotion
import com.example.ui.theme.BreakingAmber
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.NewsCrimson
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StickerToolPanel(
    project: NewsProject,
    studioSettings: StudioSettings,
    onAddSticker: (AnimatedStickerKind) -> Unit,
    onAddCatalogSticker: (StickerCatalogEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onImportCustomGifSticker: () -> Unit,
    onSelectContentStyle: (AutoContentStyle) -> Unit,
    onAutoGenerateScenes: () -> Unit,
    onAutoDocumentaryReel: () -> Unit,
    onAutoMatchStickersOnly: () -> Unit,
    onUpdateSticker: (String, Boolean, (AnimatedStickerItem) -> AnimatedStickerItem) -> Unit,
    onDuplicateSticker: (String) -> Unit,
    onShuffleCardStyles: () -> Unit,
    onRemoveSticker: (String) -> Unit,
    onClearAllStickers: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(StickerCategory.ALL) }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStickerId by remember(project.animatedStickers.size) {
        mutableStateOf(project.animatedStickers.lastOrNull()?.id)
    }
    val listState = rememberLazyListState()

    // Throttled ~15fps preview clock that pauses while scrolling for butter-smooth mobile performance
    var previewClockMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        val start = System.currentTimeMillis()
        while (isActive) {
            if (!listState.isScrollInProgress) {
                previewClockMs = System.currentTimeMillis() - start
            }
            delay(65L)
        }
    }

    val allCatalog = remember { StickerCatalogRegistry.allEntries }
    val searchBlobs = remember { StickerCatalogRegistry.searchBlobById }
    val recentEntries = remember(studioSettings.recentCatalogIds) {
        studioSettings.recentCatalogIds.mapNotNull { StickerCatalogRegistry.findById(it) }
    }
    val filteredEntries = remember(selectedCategory, showFavoritesOnly, studioSettings.favoriteCatalogIds, searchQuery, allCatalog) {
        val q = searchQuery.trim().lowercase()
        allCatalog.filter { entry ->
            val favOk = !showFavoritesOnly || (entry.id in studioSettings.favoriteCatalogIds)
            val catOk = selectedCategory == StickerCategory.ALL || entry.category == selectedCategory
            val qOk = q.isEmpty() || (searchBlobs[entry.id]?.contains(q) == true)
            favOk && catOk && qOk
        }
    }
    val entryPairs = remember(filteredEntries) { filteredEntries.chunked(2) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Offline Auto-Storyboard & Documentary Explainer Hero Card
        item(key = "hero_storyboard") {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BroadcastCyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = BroadcastCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Offline Auto Visuals (${allCatalog.size}+ Elements)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "স্ক্রিপ্ট বা অডিও অনুযায়ী ডকুমেন্টারি, তথ্যবহুল, ফানি/মিম বা রোস্টিং নিউজ স্টাইলে অটো মোশন কার্ড, কাইনেটিক টেক্সট ও ব্যাকগ্রাউন্ড তৈরি হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AutoContentStyle.entries) { style ->
                            FilterChip(
                                selected = project.contentStyle == style,
                                onClick = { onSelectContentStyle(style) },
                                label = { Text("${style.bnLabel} (${style.label})", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BroadcastCyan,
                                    selectedLabelColor = StudioBlack
                                ),
                                modifier = Modifier.testTag("sticker_style_${style.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAutoDocumentaryReel,
                            colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auto_doc_reel_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Doc Reel", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onAutoGenerateScenes,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BreakingAmber.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auto_generate_scenes_button")
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, tint = BreakingAmber, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Auto Scenes", color = BreakingAmber, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onAutoMatchStickersOnly,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BroadcastCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_match_stickers_button")
                    ) {
                        Text("Match Stickers Only (Keep Current Clips)", color = BroadcastCyan, maxLines = 1)
                    }
                }
            }
        }

        // 2. Active Stickers Placed on Timeline
        if (project.animatedStickers.isNotEmpty()) {
            item(key = "active_stickers_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Active Stickers (${project.animatedStickers.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onShuffleCardStyles,
                                modifier = Modifier.testTag("shuffle_card_styles_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BreakingAmber, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upgrade Cards", color = BreakingAmber)
                            }
                            TextButton(onClick = onClearAllStickers) {
                                Text("Clear All", color = NewsCrimson)
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(project.animatedStickers, key = { it.id }) { st ->
                            val isSel = st.id == selectedStickerId
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedStickerId = st.id
                                    onSeekTo(st.startMs + 80L)
                                },
                                label = { Text("${st.label} (${formatMs(st.startMs)})", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NewsCrimson,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    val selectedSticker = project.animatedStickers.firstOrNull { it.id == selectedStickerId }
                    if (selectedSticker != null) {
                        Surface(
                            color = StudioSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StudioOutline)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${selectedSticker.label} • ${formatMs(selectedSticker.startMs)} - ${formatMs(selectedSticker.endMs)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BroadcastCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(
                                            onClick = { onDuplicateSticker(selectedSticker.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("duplicate_sticker_button")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate sticker", tint = BreakingAmber, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onRemoveSticker(selectedSticker.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove sticker", tint = NewsCrimson, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                if (selectedSticker.customGifUri == null) {
                                    if (selectedSticker.kind == AnimatedStickerKind.DYNAMIC_KEYWORD_CARD) {
                                        OutlinedTextField(
                                            value = selectedSticker.label,
                                            onValueChange = { txt ->
                                                onUpdateSticker(selectedSticker.id, false) { it.copy(label = txt.take(28)) }
                                            },
                                            label = { Text("Keyword Card Text") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = selectedSticker.calloutBadge,
                                            onValueChange = { txt ->
                                                onUpdateSticker(selectedSticker.id, false) { it.copy(calloutBadge = txt.take(26)) }
                                            },
                                            label = { Text("Floating Pill Badge") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilterChip(
                                            selected = selectedSticker.isNegated,
                                            onClick = {
                                                onUpdateSticker(selectedSticker.id, true) { it.copy(isNegated = !it.isNegated) }
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(15.dp))
                                            },
                                            label = { Text("Red ✕") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = NewsCrimson,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(MotionCardStyle.entries) { style ->
                                            FilterChip(
                                                selected = selectedSticker.motionCardStyle == style,
                                                onClick = {
                                                    onUpdateSticker(selectedSticker.id, true) { it.copy(motionCardStyle = style) }
                                                },
                                                label = { Text(style.label, maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BreakingAmber,
                                                    selectedLabelColor = StudioBlack
                                                )
                                            )
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(StickerMotion.entries) { m ->
                                            FilterChip(
                                                selected = selectedSticker.motion == m,
                                                onClick = {
                                                    onUpdateSticker(selectedSticker.id, true) { it.copy(motion = m) }
                                                },
                                                label = { Text(m.label, maxLines = 1) }
                                            )
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(AutoSfxKind.entries) { sfx ->
                                            FilterChip(
                                                selected = selectedSticker.sfxKind == sfx,
                                                onClick = {
                                                    onUpdateSticker(selectedSticker.id, true) { it.copy(sfxKind = sfx) }
                                                },
                                                label = { Text("SFX: ${sfx.label}", maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BroadcastCyan,
                                                    selectedLabelColor = StudioBlack
                                                )
                                            )
                                        }
                                    }
                                }

                                Text("Timing Trim (${formatMs(selectedSticker.startMs)} - ${formatMs(selectedSticker.endMs)})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                val projDur = project.totalDurationMs.coerceAtLeast(selectedSticker.endMs).coerceAtLeast(2000L).toFloat()
                                RangeSlider(
                                    value = selectedSticker.startMs.toFloat().coerceIn(0f, projDur - 400f)..selectedSticker.endMs.toFloat().coerceIn(400f, projDur),
                                    onValueChange = { range ->
                                        val s = range.start.toLong().coerceAtLeast(0L)
                                        val e = range.endInclusive.toLong().coerceAtLeast(s + 400L)
                                        onUpdateSticker(selectedSticker.id, false) { it.copy(startMs = s, endMs = e) }
                                    },
                                    valueRange = 0f..projDur,
                                    colors = SliderDefaults.colors(thumbColor = BreakingAmber, activeTrackColor = BreakingAmber)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            onUpdateSticker(selectedSticker.id, true) {
                                                it.copy(endMs = (it.endMs + 2000L).coerceAtMost(projDur.toLong()))
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("sticker_plus_2s_button")
                                    ) {
                                        Text("+2s", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onUpdateSticker(selectedSticker.id, true) {
                                                it.copy(startMs = 0L, endMs = projDur.toLong())
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("sticker_full_duration_button")
                                    ) {
                                        Text("Full Video", style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                Text("Size: ${(selectedSticker.scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Slider(
                                    value = selectedSticker.scale,
                                    onValueChange = { s -> onUpdateSticker(selectedSticker.id, false) { it.copy(scale = s) } },
                                    valueRange = 0.5f..1.8f,
                                    colors = SliderDefaults.colors(thumbColor = BroadcastCyan, activeTrackColor = BroadcastCyan)
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Pos X", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Slider(
                                            value = selectedSticker.xNorm,
                                            onValueChange = { x -> onUpdateSticker(selectedSticker.id, false) { it.copy(xNorm = x) } },
                                            valueRange = 0.14f..0.86f
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Pos Y", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Slider(
                                            value = selectedSticker.yNorm,
                                            onValueChange = { y -> onUpdateSticker(selectedSticker.id, false) { it.copy(yNorm = y) } },
                                            valueRange = 0.16f..0.78f
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Browser Header + Search + Category Filter Pills
        item(key = "catalog_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Pack (${filteredEntries.size}/${allCatalog.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    OutlinedButton(
                        onClick = onImportCustomGifSticker,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload GIF", style = MaterialTheme.typography.labelSmall)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    placeholder = { Text("Search (Arrow, Glitch, চোর, হুজুর, সেনাবাহিনী, ভুত, টাইম মেশিন...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val quickTopics = remember {
                    listOf(
                        "VIP", "Crown", "Live", "Podcast", "Holo", "DNA", "Lock", "Radar", "Diamond",
                        "2D Motion", "Ring", "Progress", "Bell", "Pin", "Sparkle", "Equalizer",
                        "Roast", "Funny", "Meme", "Kinetic", "Stat", "Fact", "Quote", "Genius",
                        "Airspace", "Peace", "Headline", "Sovereignty",
                        "QR", "Website", "Space", "Compare", "PDF",
                        "Arrow", "Doodle", "Glitch", "Ghost", "Army",
                        "চোর", "হুজুর", "Time", "Celebration", "ML",
                        "Business", "Tech", "Water", "Sky", "মানুষ", "চাকু", "মারামারি", "BG"
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickTopics) { topic ->
                        val active = searchQuery.equals(topic, ignoreCase = true)
                        FilterChip(
                            selected = active,
                            onClick = { searchQuery = if (active) "" else topic },
                            label = { Text(topic, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroadcastCyan,
                                selectedLabelColor = StudioBlack
                            )
                        )
                    }
                }

                if (recentEntries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Recent Used (${recentEntries.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = BroadcastCyan
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(recentEntries, key = { "recent_${it.id}" }) { rec ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onAddCatalogSticker(rec) },
                                    label = { Text(rec.bnTitle, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "favorites_filter") {
                        FilterChip(
                            selected = showFavoritesOnly,
                            onClick = { showFavoritesOnly = !showFavoritesOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (showFavoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Favorites (${studioSettings.favoriteCatalogIds.size})", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BreakingAmber,
                                selectedLabelColor = StudioBlack
                            ),
                            modifier = Modifier.testTag("favorites_filter_chip")
                        )
                    }
                    items(StickerCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color.White,
                                selectedLabelColor = StudioBlack
                            )
                        )
                    }
                }
            }
        }

        // 4. Virtualized 2-column Animated Pack Grid (renders only visible rows -> smooth 60fps for 10,600+ items!)
        items(
            items = entryPairs,
            key = { pair -> pair.first().id }
        ) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { entry ->
                    val isFav = entry.id in studioSettings.favoriteCatalogIds
                    CatalogStickerPackCard(
                        entry = entry,
                        isFavorite = isFav,
                        clockMs = previewClockMs,
                        onToggleFavorite = { onToggleFavorite(entry.id) },
                        onUse = {
                            if (entry.id == "ui_dynamic_keyword") {
                                onAddSticker(AnimatedStickerKind.DYNAMIC_KEYWORD_CARD)
                            } else {
                                onAddCatalogSticker(entry)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CatalogStickerPackCard(
    entry: StickerCatalogEntry,
    isFavorite: Boolean,
    clockMs: Long,
    onToggleFavorite: () -> Unit,
    onUse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF161B26),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isFavorite) BreakingAmber.copy(alpha = 0.65f) else StudioOutline),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onUse)
            .testTag("sticker_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0E131D)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(62.dp)) {
                    drawIntoCanvas { canvas ->
                        AnimatedStickerCanvasRenderer.drawSticker(
                            canvas = canvas.nativeCanvas,
                            kind = entry.baseKind,
                            centerX = size.width / 2f,
                            centerY = size.height / 2f,
                            sizePx = size.minDimension * 0.78f,
                            timeMs = clockMs,
                            motion = entry.motion,
                            alpha = 255,
                            applyMotion = true,
                            labelText = if (entry.baseKind == AnimatedStickerKind.DYNAMIC_KEYWORD_CARD) "KEYWORD" else entry.bnTitle,
                            catalogId = entry.id
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .testTag("fav_toggle_${entry.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFavorite) "Remove ${entry.title} from favorites" else "Save ${entry.title} to favorites",
                        tint = if (isFavorite) BreakingAmber else TextSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (entry.badgeStyle == StickerBadgeStyle.SCENE_BACKDROP_TILE) BroadcastCyan else Color.White
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (entry.badgeStyle == StickerBadgeStyle.SCENE_BACKDROP_TILE) "BG" else "USE",
                        color = StudioBlack,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = entry.bnTitle,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.title,
                style = MaterialTheme.typography.labelSmall,
                color = BreakingAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
