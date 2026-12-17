package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import com.example.data.StudioSettings
import com.example.engine.AnimatedStickerCanvasRenderer
import com.example.engine.BitmapLoader
import com.example.engine.NewsFrameRenderer
import com.example.model.AnimatedStickerItem
import com.example.model.AnimatedStickerKind
import com.example.model.AspectRatioOption
import com.example.model.ClipType
import com.example.model.FitMode
import com.example.model.MediaClip
import com.example.model.NewsProject
import com.example.model.NewsTemplate
import com.example.model.SubtitlePresetStyle
import com.example.model.SubtitleStyleConfig
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.BreakingAmber
import com.example.ui.theme.NewsCrimson
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.ExportUiState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

@Composable
fun EditorScreen(
    project: NewsProject,
    selectedClipId: String?,
    activeTab: EditorToolTab,
    isPlaying: Boolean,
    playheadFlow: StateFlow<Long>,
    canUndo: Boolean,
    canRedo: Boolean,
    isRecordingVoiceover: Boolean,
    recordingSeconds: Int,
    exportState: ExportUiState,
    studioSettings: StudioSettings,
    bitmapLoader: BitmapLoader,
    frameRenderer: NewsFrameRenderer,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectTab: (EditorToolTab) -> Unit,
    onSelectClip: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPickMedia: () -> Unit,
    onAddSampleMedia: () -> Unit,
    onAutoDocumentaryReel: () -> Unit,
    onAutoAnimateAll: () -> Unit,
    onMoveClip: (Int, Int) -> Unit,
    onUpdateClip: (String, (MediaClip) -> MediaClip) -> Unit,
    onApplyFitModeAll: (FitMode) -> Unit,
    onSplitClip: (String) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onUploadVoiceover: () -> Unit,
    onToggleRecordVoiceover: () -> Unit,
    onClearVoiceover: () -> Unit,
    onFitClipsToVoiceover: () -> Unit,
    onUpdateScript: (String) -> Unit,
    onSelectContentStyle: (com.example.model.AutoContentStyle) -> Unit,
    onSendScriptToTicker: () -> Unit,
    onUploadBgm: () -> Unit,
    onSelectBgmPreset: (String?) -> Unit,
    onUpdateAudioOptions: (Float, Float, Boolean, Boolean, Boolean) -> Unit,
    onSaveBgmAsDefault: () -> Unit,
    onToggleDefaultBgmEnabled: (Boolean) -> Unit,
    onClearDefaultBgm: () -> Unit,
    onUpdateNewsText: (
        String, String, String, String, String, Boolean, Boolean, Boolean, com.example.model.LowerThirdStyle
    ) -> Unit,
    onAddOverlay: (String, com.example.model.OverlayStyle) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onToggleProgressBar: (Boolean) -> Unit,
    onUploadSrt: () -> Unit,
    onLoadSampleSrt: () -> Unit,
    onClearSubtitles: () -> Unit,
    onSelectSubtitlePreset: (SubtitlePresetStyle) -> Unit,
    onUpdateSubtitleConfig: (Boolean, (SubtitleStyleConfig) -> SubtitleStyleConfig) -> Unit,
    onAddSticker: (AnimatedStickerKind) -> Unit,
    onAddCatalogSticker: (com.example.model.StickerCatalogEntry) -> Unit,
    onToggleFavoriteCatalogItem: (String) -> Unit,
    onImportCustomGifSticker: () -> Unit,
    onAutoGenerateScenes: () -> Unit,
    onAutoMatchStickersOnly: () -> Unit,
    onUpdateSticker: (String, Boolean, (AnimatedStickerItem) -> AnimatedStickerItem) -> Unit,
    onDuplicateSticker: (String) -> Unit,
    onShuffleCardStyles: () -> Unit,
    onRemoveSticker: (String) -> Unit,
    onClearAllStickers: () -> Unit,
    onApplyTemplate: (NewsTemplate) -> Unit,
    onChangeAspectRatio: (AspectRatioOption) -> Unit,
    onToggleLogo: (Boolean) -> Unit,
    onPickCustomLogoOrGif: () -> Unit,
    onResetDefaultLogo: () -> Unit,
    onSetChannelTag: (String) -> Unit,
    onSetLogoPosition: (com.example.model.LogoPosition) -> Unit,
    onSetLogoSize: (Float) -> Unit,
    onSetLogoOpacity: (Float) -> Unit,
    onToggleLogoPulse: (Boolean) -> Unit,
    onSaveLogoAsDefault: () -> Unit,
    onClearDefaultLogo: () -> Unit,
    onApplyFilterToAll: (com.example.model.NewsFilter) -> Unit,
    onOpenExportDialog: () -> Unit,
    onStartExport: (com.example.model.ExportResolution) -> Unit,
    onCancelExport: () -> Unit,
    onDismissExport: () -> Unit,
    onPlayVideo: (android.net.Uri?, java.io.File) -> Unit,
    onShareVideo: (android.net.Uri?, java.io.File) -> Unit
) {
    var showExportDialog by remember { mutableStateOf(false) }

    val selectedIndex = remember(project.clips, selectedClipId) {
        project.clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 }
            ?: if (project.clips.isNotEmpty()) 0 else -1
    }
    val selectedClip = project.clips.getOrNull(selectedIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // 1. Compact InShot-style Top Header with Undo / Redo & Export
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurface)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.aspectRatio.label} • ${project.clips.size} clips • ${formatMs(project.totalDurationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                    )
                }
                IconButton(onClick = onRedo, enabled = canRedo) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                    )
                }

                Button(
                    onClick = {
                        onOpenExportDialog()
                        showExportDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("export_button")
                ) {
                    Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("EXPORT", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 2 & 3. Isolated Live Broadcast Preview Stage & Transport Bar (avoids full-tree recomposition at 30fps)
        PlaybackStageAndScrubber(
            project = project,
            isPlaying = isPlaying,
            playheadFlow = playheadFlow,
            lowRamMode = studioSettings.lowRamMode,
            frameRenderer = frameRenderer,
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onAutoAnimateAll = onAutoAnimateAll,
            onUpdateStickerPosition = { stickerId, newX, newY ->
                onUpdateSticker(stickerId, false) { it.copy(xNorm = newX, yNorm = newY) }
            },
            stageModifier = Modifier
                .fillMaxWidth()
                .weight(0.38f)
        )

        // 4. Mobile-Optimized Drag-and-Drop Timeline Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0D111A))
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val density = LocalDensity.current
            val cardWidthPx = with(density) { 88.dp.toPx() }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Surface(
                        color = NewsCrimson,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .size(width = 48.dp, height = 64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onPickMedia)
                            .testTag("timeline_add_media_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Add photos or videos", tint = Color.White)
                        }
                    }
                }

                itemsIndexed(project.clips, key = { _, c -> c.id }) { idx, clip ->
                    val isSelected = clip.id == selectedClip?.id
                    var dragOffsetX by remember(clip.id) { mutableFloatStateOf(0f) }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimelineClipCard(
                            clip = clip,
                            isSelected = isSelected,
                            bitmapLoader = bitmapLoader,
                            modifier = Modifier
                                .pointerInput(idx, project.clips.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            onSelectClip(clip.id)
                                            dragOffsetX = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetX += dragAmount.x
                                            if (dragOffsetX > cardWidthPx * 0.65f && idx < project.clips.lastIndex) {
                                                onMoveClip(idx, idx + 1)
                                                dragOffsetX = 0f
                                            } else if (dragOffsetX < -cardWidthPx * 0.65f && idx > 0) {
                                                onMoveClip(idx, idx - 1)
                                                dragOffsetX = 0f
                                            }
                                        },
                                        onDragEnd = { dragOffsetX = 0f },
                                        onDragCancel = { dragOffsetX = 0f }
                                    )
                                }
                                .clickable {
                                    onSelectClip(clip.id)
                                    onSelectTab(EditorToolTab.MEDIA)
                                }
                        )

                        if (idx < project.clips.lastIndex) {
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                color = StudioSurfaceHighest,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, StudioOutline),
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onSelectClip(clip.id)
                                        onSelectTab(EditorToolTab.MEDIA)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = "Transition ${clip.transitionOut.label}",
                                        tint = BreakingAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioSurfaceElevated)
                    .clickable { onSelectTab(EditorToolTab.AUDIO) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = BroadcastCyan, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (project.audio.voiceoverUri != null) "VO: ${project.audio.voiceoverName}" else "Tap for Voiceover & Teleprompter",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (project.audio.voiceoverUri != null) BroadcastCyan else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = BreakingAmber, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            project.subtitles.cues.isNotEmpty() -> "SRT: ${project.subtitles.cues.size} cues"
                            project.audio.bgmUri != null -> project.audio.bgmName
                            project.audio.bgmPresetId != null -> "News Bed"
                            else -> "No BGM"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (project.subtitles.cues.isNotEmpty()) BroadcastCyan else BreakingAmber,
                        maxLines = 1
                    )
                }
            }
        }

        // 5. Active Tool Inspector Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .background(StudioSurface)
        ) {
            when (activeTab) {
                EditorToolTab.MEDIA -> ClipsToolPanel(
                    project = project,
                    selectedClip = selectedClip,
                    selectedIndex = selectedIndex,
                    onAddMedia = onPickMedia,
                    onAddSampleMedia = onAddSampleMedia,
                    onAutoDocumentaryReel = onAutoDocumentaryReel,
                    onAutoAnimateAll = onAutoAnimateAll,
                    onMoveClip = onMoveClip,
                    onUpdateClip = onUpdateClip,
                    onApplyFitModeAll = onApplyFitModeAll,
                    onSplitClip = onSplitClip,
                    onDuplicateClip = onDuplicateClip,
                    onDeleteClip = onDeleteClip
                )
                EditorToolTab.AUDIO -> AudioToolPanel(
                    project = project,
                    studioSettings = studioSettings,
                    isRecording = isRecordingVoiceover,
                    recordingSeconds = recordingSeconds,
                    onUploadVoiceover = onUploadVoiceover,
                    onToggleRecordVoiceover = onToggleRecordVoiceover,
                    onClearVoiceover = onClearVoiceover,
                    onFitClipsToVoiceover = onFitClipsToVoiceover,
                    onUpdateScript = onUpdateScript,
                    onSelectContentStyle = onSelectContentStyle,
                    onSendScriptToTicker = onSendScriptToTicker,
                    onAutoGenerateScenes = onAutoGenerateScenes,
                    onAutoDocumentaryReel = onAutoDocumentaryReel,
                    onUploadBgm = onUploadBgm,
                    onSelectBgmPreset = onSelectBgmPreset,
                    onUpdateAudioOptions = onUpdateAudioOptions,
                    onSaveBgmAsDefault = onSaveBgmAsDefault,
                    onToggleDefaultBgmEnabled = onToggleDefaultBgmEnabled,
                    onClearDefaultBgm = onClearDefaultBgm
                )
                EditorToolTab.SUBTITLES -> SubtitleToolPanel(
                    subtitles = project.subtitles,
                    onUploadSrt = onUploadSrt,
                    onLoadSampleSrt = onLoadSampleSrt,
                    onClearSubtitles = onClearSubtitles,
                    onSeekToCue = onSeekTo,
                    onSelectPreset = onSelectSubtitlePreset,
                    onUpdateConfig = onUpdateSubtitleConfig,
                    onAutoMotionReel = onAutoGenerateScenes
                )
                EditorToolTab.STICKERS -> StickerToolPanel(
                    project = project,
                    studioSettings = studioSettings,
                    onAddSticker = onAddSticker,
                    onAddCatalogSticker = onAddCatalogSticker,
                    onToggleFavorite = onToggleFavoriteCatalogItem,
                    onImportCustomGifSticker = onImportCustomGifSticker,
                    onSelectContentStyle = onSelectContentStyle,
                    onAutoGenerateScenes = onAutoGenerateScenes,
                    onAutoDocumentaryReel = onAutoDocumentaryReel,
                    onAutoMatchStickersOnly = onAutoMatchStickersOnly,
                    onUpdateSticker = onUpdateSticker,
                    onDuplicateSticker = onDuplicateSticker,
                    onShuffleCardStyles = onShuffleCardStyles,
                    onRemoveSticker = onRemoveSticker,
                    onClearAllStickers = onClearAllStickers,
                    onSeekTo = onSeekTo
                )
                EditorToolTab.TEXT -> TextToolPanel(
                    project = project,
                    onUpdateNewsText = { h, sub, tick, src, badge, showB, showL, showT, style ->
                        onUpdateNewsText(h, sub, tick, src, badge, showB, showL, showT, style)
                    },
                    onAddOverlay = onAddOverlay,
                    onRemoveOverlay = onRemoveOverlay,
                    onToggleProgressBar = onToggleProgressBar
                )
                EditorToolTab.TEMPLATES -> TemplatesToolPanel(
                    project = project,
                    onApplyTemplate = onApplyTemplate,
                    onChangeAspectRatio = onChangeAspectRatio
                )
                EditorToolTab.LOGO -> LogoGifToolPanel(
                    project = project,
                    studioSettings = studioSettings,
                    onToggleLogo = onToggleLogo,
                    onPickCustomLogoOrGif = onPickCustomLogoOrGif,
                    onResetDefaultLogo = onResetDefaultLogo,
                    onSetChannelTag = onSetChannelTag,
                    onSetPosition = onSetLogoPosition,
                    onSetSize = onSetLogoSize,
                    onSetOpacity = onSetLogoOpacity,
                    onTogglePulse = onToggleLogoPulse,
                    onSaveAsDefault = onSaveLogoAsDefault,
                    onClearDefaultLogo = onClearDefaultLogo
                )
                EditorToolTab.FILTER -> FilterToolPanel(
                    selectedClip = selectedClip,
                    onSelectFilterForClip = { filter ->
                        selectedClip?.let { c -> onUpdateClip(c.id) { it.copy(filter = filter) } }
                    },
                    onUpdateTone = { bright, cont ->
                        selectedClip?.let { c -> onUpdateClip(c.id) { it.copy(brightness = bright, contrast = cont) } }
                    },
                    onApplyFilterToAll = onApplyFilterToAll
                )
            }
        }

        // 6. Bottom InShot-style Tool Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioBlack)
                .border(1.dp, StudioOutline)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            EditorToolTab.entries.forEach { tab ->
                val isSelected = activeTab == tab
                val icon: ImageVector = when (tab) {
                    EditorToolTab.MEDIA -> Icons.Default.Movie
                    EditorToolTab.AUDIO -> Icons.Default.MusicNote
                    EditorToolTab.SUBTITLES -> Icons.Default.Subtitles
                    EditorToolTab.STICKERS -> Icons.Default.EmojiEmotions
                    EditorToolTab.TEXT -> Icons.Default.TextFields
                    EditorToolTab.TEMPLATES -> Icons.Default.DashboardCustomize
                    EditorToolTab.LOGO -> Icons.Default.Verified
                    EditorToolTab.FILTER -> Icons.Default.FilterVintage
                }
                Column(
                    modifier = Modifier
                        .width(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 2.dp, vertical = 6.dp)
                        .testTag("tool_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (isSelected) NewsCrimson else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) TextPrimary else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        ExportModalDialog(
            exportState = exportState,
            defaultResolution = studioSettings.defaultResolution,
            onStartExport = onStartExport,
            onCancelExport = onCancelExport,
            onDismiss = {
                showExportDialog = false
                onDismissExport()
            },
            onPlayVideo = onPlayVideo,
            onShareVideo = onShareVideo
        )
    }
}

@Composable
private fun PlaybackStageAndScrubber(
    project: NewsProject,
    isPlaying: Boolean,
    playheadFlow: StateFlow<Long>,
    lowRamMode: Boolean,
    frameRenderer: NewsFrameRenderer,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onAutoAnimateAll: () -> Unit,
    onUpdateStickerPosition: (String, Float, Float) -> Unit,
    stageModifier: Modifier = Modifier
) {
    val playheadMs by playheadFlow.collectAsStateWithLifecycle()
    val targetBitmapDim = if (lowRamMode) 480 else 640
    var dragEditMode by remember { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize(1, 1)) }
    var activeDragStickerId by remember { mutableStateOf<String?>(null) }
    var snapXActive by remember { mutableStateOf(false) }
    var snapYActive by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = stageModifier
            .background(Color(0xFF05070B))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        val targetRatio = project.aspectRatio.ratio
        val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
        val previewModifier = if (containerRatio > targetRatio) {
            Modifier
                .fillMaxHeight()
                .aspectRatio(targetRatio)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(targetRatio)
        }

        Box(
            modifier = previewModifier
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = if (dragEditMode) 2.dp else 1.dp,
                    color = if (dragEditMode) BroadcastCyan else StudioOutline,
                    shape = RoundedCornerShape(10.dp)
                )
                .onSizeChanged { stageSize = it }
                .pointerInput(dragEditMode, project.animatedStickers, playheadMs, isPlaying) {
                    if (!dragEditMode) return@pointerInput
                    var curX = 0.5f
                    var curY = 0.5f
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val sw = stageSize.width.coerceAtLeast(1).toFloat()
                            val sh = stageSize.height.coerceAtLeast(1).toFloat()
                            val nx = (startOffset.x / sw).coerceIn(0f, 1f)
                            val ny = (startOffset.y / sh).coerceIn(0f, 1f)
                            val visible = project.animatedStickers.filter { playheadMs in it.startMs..it.endMs }
                            val pool = visible.ifEmpty { project.animatedStickers }
                            val target = pool.minByOrNull { st ->
                                hypot(st.xNorm - nx, st.yNorm - ny)
                            }
                            activeDragStickerId = target?.id
                            if (target != null) {
                                curX = target.xNorm
                                curY = target.yNorm
                                if (isPlaying) onTogglePlayPause()
                            }
                        },
                        onDrag = { change, dragAmount ->
                            val id = activeDragStickerId ?: return@detectDragGestures
                            change.consume()
                            val sw = stageSize.width.coerceAtLeast(1).toFloat()
                            val sh = stageSize.height.coerceAtLeast(1).toFloat()
                            curX = (curX + dragAmount.x / sw).coerceIn(0.12f, 0.88f)
                            curY = (curY + dragAmount.y / sh).coerceIn(0.14f, 0.80f)
                            val sx = if (abs(curX - 0.50f) < 0.025f) {
                                snapXActive = true
                                0.50f
                            } else {
                                snapXActive = false
                                curX
                            }
                            val sy = if (abs(curY - 0.50f) < 0.025f) {
                                snapYActive = true
                                0.50f
                            } else {
                                snapYActive = false
                                curY
                            }
                            onUpdateStickerPosition(id, sx, sy)
                        },
                        onDragEnd = {
                            snapXActive = false
                            snapYActive = false
                            activeDragStickerId = null
                        },
                        onDragCancel = {
                            snapXActive = false
                            snapYActive = false
                            activeDragStickerId = null
                        }
                    )
                }
                .then(
                    if (dragEditMode) Modifier else Modifier.clickable(onClick = onTogglePlayPause)
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width.toInt().coerceAtLeast(2)
                val h = size.height.toInt().coerceAtLeast(2)
                drawIntoCanvas { canvas ->
                    frameRenderer.renderFrame(
                        canvas = canvas.nativeCanvas,
                        width = w,
                        height = h,
                        project = project,
                        positionMs = playheadMs,
                        targetBitmapDim = targetBitmapDim
                    )
                }

                if (dragEditMode) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    drawLine(
                        color = if (snapXActive) BroadcastCyan else BroadcastCyan.copy(alpha = 0.28f),
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = if (snapXActive) 3f else 1.5f,
                        pathEffect = dash
                    )
                    drawLine(
                        color = if (snapYActive) BroadcastCyan else BroadcastCyan.copy(alpha = 0.28f),
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = if (snapYActive) 3f else 1.5f,
                        pathEffect = dash
                    )
                }
            }

            if (dragEditMode) {
                Surface(
                    color = BroadcastCyan.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "DRAG STICKER MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioBlack,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("play_pause_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White
            )
        }

        Text(
            text = formatMs(playheadMs),
            style = MaterialTheme.typography.labelSmall,
            color = BroadcastCyan
        )

        val maxMs = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
        Slider(
            value = playheadMs.toFloat().coerceIn(0f, maxMs),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..maxMs,
            colors = SliderDefaults.colors(thumbColor = NewsCrimson, activeTrackColor = NewsCrimson),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )

        Text(
            text = formatMs(project.totalDurationMs),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )

        IconButton(
            onClick = { dragEditMode = !dragEditMode },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("stage_drag_mode_button")
        ) {
            Icon(
                imageVector = Icons.Default.OpenWith,
                contentDescription = if (dragEditMode) "Exit Sticker Drag Mode" else "Drag Stickers on Stage",
                tint = if (dragEditMode) BroadcastCyan else TextSecondary
            )
        }

        IconButton(
            onClick = onAutoAnimateAll,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Auto-Animate All",
                tint = BreakingAmber
            )
        }
    }
}

@Composable
private fun TimelineClipCard(
    clip: MediaClip,
    isSelected: Boolean,
    bitmapLoader: BitmapLoader,
    modifier: Modifier = Modifier
) {
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = clip.uri) {
        if (clip.type != ClipType.ANIMATED_SCENE) {
            value = withContext(Dispatchers.IO) {
                bitmapLoader.loadBitmap(clip.uri, targetMaxDim = 180)
            }
        }
    }

    Box(
        modifier = modifier
            .size(width = 86.dp, height = 64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceElevated)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) NewsCrimson else StudioOutline,
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        if (clip.type == ClipType.ANIMATED_SCENE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    AnimatedStickerCanvasRenderer.drawAnimatedSceneBackdrop(
                        canvas = canvas.nativeCanvas,
                        w = size.width.toInt().coerceAtLeast(2),
                        h = size.height.toInt().coerceAtLeast(2),
                        categoryName = clip.sceneThemeId,
                        progress = 0.35f,
                        localMs = 800L,
                        alpha = 255
                    )
                }
            }
        } else {
            thumb?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = clip.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = clip.motionPreset.shortTag,
                style = MaterialTheme.typography.labelSmall,
                color = BroadcastCyan
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = String.format("%.1fs", clip.durationMs / 1000f),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}
