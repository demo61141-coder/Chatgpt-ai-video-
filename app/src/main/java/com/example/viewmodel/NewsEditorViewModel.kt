package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NewsCutDatabase
import com.example.data.NewsProjectRepository
import com.example.data.StudioPreferences
import com.example.data.StudioSettings
import com.example.engine.BitmapLoader
import com.example.engine.ExportProgress
import com.example.engine.ExportResult
import com.example.engine.Mp4VideoExporter
import com.example.engine.NewsFrameRenderer
import com.example.engine.OfflineStoryboardEngine
import com.example.engine.PreviewAudioController
import com.example.engine.SrtParser
import com.example.engine.VoiceoverRecorder
import com.example.model.AnimatedStickerItem
import com.example.model.AnimatedStickerKind
import com.example.model.AspectRatioOption
import com.example.model.AudioConfig
import com.example.model.AutoContentStyle
import com.example.model.ClipType
import com.example.model.ExportResolution
import com.example.model.FitMode
import com.example.model.LogoConfig
import com.example.model.LowerThirdStyle
import com.example.model.MediaClip
import com.example.model.MotionCardStyle
import com.example.model.NewsFilter
import com.example.model.NewsProject
import com.example.model.NewsTemplate
import com.example.model.NewsTemplateCatalog
import com.example.model.NewsTransition
import com.example.model.OverlayStyle
import com.example.model.PhotoMotionPreset
import com.example.model.StickerBadgeStyle
import com.example.model.StickerCatalogEntry
import com.example.model.StickerCategory
import com.example.model.SubtitleAnimation
import com.example.model.SubtitleCue
import com.example.model.SubtitleLineMode
import com.example.model.SubtitlePresetStyle
import com.example.model.SubtitleStyleConfig
import com.example.model.TextOverlayItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Running(val progress: ExportProgress) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

enum class EditorToolTab(val label: String) {
    MEDIA("Clips"),
    AUDIO("Audio"),
    SUBTITLES("SRT"),
    STICKERS("Stickers"),
    TEXT("Text"),
    TEMPLATES("Style"),
    LOGO("Logo"),
    FILTER("Filter")
}

class NewsEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val db = NewsCutDatabase.getInstance(context)
    private val repository = NewsProjectRepository(db.projectDao())
    private val prefs = StudioPreferences(context)

    val bitmapLoader = BitmapLoader(context)
    val frameRenderer = NewsFrameRenderer(context, bitmapLoader)
    private val exporter = Mp4VideoExporter(context, bitmapLoader, frameRenderer)
    private val previewAudio = PreviewAudioController(context)
    private val voiceRecorder = VoiceoverRecorder(context)

    val savedProjects: StateFlow<List<NewsProject>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studioSettings: StateFlow<StudioSettings> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    private val _currentProject = MutableStateFlow(createDefaultProject(NewsTemplateCatalog.templates.first()))
    val currentProject: StateFlow<NewsProject> = _currentProject.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _activeToolTab = MutableStateFlow(EditorToolTab.MEDIA)
    val activeToolTab: StateFlow<EditorToolTab> = _activeToolTab.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _isRecordingVoiceover = MutableStateFlow(false)
    val isRecordingVoiceover: StateFlow<Boolean> = _isRecordingVoiceover.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    // Undo / Redo Stacks (bounded to 20 snapshots for 1GB-2GB RAM safety)
    private val undoStack = ArrayDeque<NewsProject>()
    private val redoStack = ArrayDeque<NewsProject>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var playbackJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var exportJob: Job? = null
    private var autoSaveJob: Job? = null
    private var hasUserEdited = false

    init {
        viewModelScope.launch {
            val saved = prefs.settings.first()
            if (!hasUserEdited && _currentProject.value.clips.isEmpty()) {
                val tpl = NewsTemplateCatalog.getById(_currentProject.value.templateId)
                _currentProject.value = _currentProject.value.copy(
                    logo = saved.toLogoConfig(),
                    audio = saved.toAudioConfig(tpl.defaultBgmPresetId)
                )
            }
        }
    }

    private fun createDefaultProject(template: NewsTemplate): NewsProject {
        val settings = studioSettings.value
        return NewsProject(
            title = template.name,
            templateId = template.id,
            aspectRatio = template.aspectRatio,
            primaryColorHex = template.primaryColorHex,
            accentColorHex = template.accentColorHex,
            lowerThirdStyle = template.lowerThirdStyle,
            liveBadgeLabel = template.defaultBadgeLabel,
            headlineText = template.sampleHeadline,
            tickerText = template.sampleTicker,
            audio = settings.toAudioConfig(template.defaultBgmPresetId),
            logo = settings.toLogoConfig()
        )
    }

    fun startNewProjectFromTemplate(template: NewsTemplate, includeSampleMedia: Boolean = false) {
        pause()
        clearHistory()
        val base = createDefaultProject(template)
        val clips = if (includeSampleMedia) buildSampleClips(template) else emptyList()
        val updated = base.copy(clips = clips)
        _currentProject.value = updated
        _selectedClipId.value = clips.firstOrNull()?.id
        _playheadMs.value = 0L
        _activeToolTab.value = EditorToolTab.MEDIA
        scheduleAutoSave(updated)
    }

    fun createQuickSampleNewsProject() {
        val template = NewsTemplateCatalog.getById("breaking_24")
        startNewProjectFromTemplate(template, includeSampleMedia = true)
    }

    fun openProject(project: NewsProject) {
        pause()
        clearHistory()
        _currentProject.value = project
        _selectedClipId.value = project.clips.firstOrNull()?.id
        _playheadMs.value = 0L
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
        }
    }

    fun setActiveToolTab(tab: EditorToolTab) {
        _activeToolTab.value = tab
    }

    fun selectClip(clipId: String?) {
        _selectedClipId.value = clipId
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_currentProject.value)
        _currentProject.value = prev
        syncHistoryFlags()
        scheduleAutoSave(prev)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_currentProject.value)
        _currentProject.value = next
        syncHistoryFlags()
        scheduleAutoSave(next)
    }

    private fun clearHistory() {
        undoStack.clear()
        redoStack.clear()
        syncHistoryFlags()
    }

    private fun syncHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun buildSampleClips(template: NewsTemplate): List<MediaClip> {
        val uris = listOf(
            "drawable://img_sample_news_city" to "Capital Skyline",
            "drawable://img_sample_news_tech" to "Financial District",
            "drawable://img_studio_hero" to "Broadcast Desk"
        )
        return uris.mapIndexed { idx, (uri, title) ->
            MediaClip(
                uri = uri,
                type = ClipType.PHOTO,
                title = title,
                durationMs = template.defaultClipDurationMs,
                motionPreset = template.defaultMotionCycle[idx % template.defaultMotionCycle.size],
                transitionOut = template.defaultTransitionCycle[idx % template.defaultTransitionCycle.size],
                filter = template.defaultFilter
            )
        }
    }

    fun addVisualMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val project = _currentProject.value
            val template = NewsTemplateCatalog.getById(project.templateId)
            val startIndex = project.clips.size

            val newClips = uris.mapIndexed { offset, uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val mime = context.contentResolver.getType(uri) ?: ""
                val isVideo = mime.startsWith("video/")
                val dur = if (isVideo) {
                    bitmapLoader.probeVideoDurationMs(uri).coerceIn(1500L, 60_000L)
                } else {
                    template.defaultClipDurationMs
                }
                val idx = startIndex + offset
                MediaClip(
                    uri = uri.toString(),
                    type = if (isVideo) ClipType.VIDEO else ClipType.PHOTO,
                    title = queryDisplayName(uri) ?: if (isVideo) "Video ${idx + 1}" else "Photo ${idx + 1}",
                    durationMs = dur,
                    sourceDurationMs = dur,
                    trimStartMs = 0L,
                    trimEndMs = dur,
                    motionPreset = if (isVideo) {
                        PhotoMotionPreset.STATIC
                    } else {
                        template.defaultMotionCycle[idx % template.defaultMotionCycle.size]
                    },
                    transitionOut = template.defaultTransitionCycle[idx % template.defaultTransitionCycle.size],
                    filter = template.defaultFilter
                )
            }

            val updatedClips = project.clips + newClips
            updateProject(project.copy(clips = updatedClips))
            if (_selectedClipId.value == null) {
                _selectedClipId.value = newClips.firstOrNull()?.id
            }
        }
    }

    fun addSamplePhotosToCurrentProject() {
        val project = _currentProject.value
        val template = NewsTemplateCatalog.getById(project.templateId)
        val samples = buildSampleClips(template)
        updateProject(project.copy(clips = project.clips + samples))
        if (_selectedClipId.value == null) {
            _selectedClipId.value = samples.firstOrNull()?.id
        }
    }

    fun moveClip(fromIndex: Int, toIndex: Int) {
        val list = _currentProject.value.clips.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        updateProject(_currentProject.value.copy(clips = list))
    }

    fun updateClip(clipId: String, recordUndo: Boolean = true, transform: (MediaClip) -> MediaClip) {
        val updated = _currentProject.value.clips.map { if (it.id == clipId) transform(it) else it }
        updateProject(_currentProject.value.copy(clips = updated), recordUndo = recordUndo)
    }

    fun duplicateClip(clipId: String) {
        val list = _currentProject.value.clips.toMutableList()
        val idx = list.indexOfFirst { it.id == clipId }
        if (idx < 0) return
        val copy = list[idx].copy(id = UUID.randomUUID().toString(), title = "${list[idx].title} (Copy)")
        list.add(idx + 1, copy)
        updateProject(_currentProject.value.copy(clips = list))
        _selectedClipId.value = copy.id
    }

    fun splitClipAtPlayhead(clipId: String) {
        val list = _currentProject.value.clips.toMutableList()
        val idx = list.indexOfFirst { it.id == clipId }
        if (idx < 0) return
        val target = list[idx]
        if (target.durationMs < 2000L) return
        val half = target.durationMs / 2L
        val first = target.copy(
            durationMs = half,
            trimEndMs = target.trimStartMs + half
        )
        val second = target.copy(
            id = UUID.randomUUID().toString(),
            title = "${target.title} B",
            durationMs = target.durationMs - half,
            trimStartMs = target.trimStartMs + half
        )
        list[idx] = first
        list.add(idx + 1, second)
        updateProject(_currentProject.value.copy(clips = list))
    }

    fun removeClip(clipId: String) {
        val updated = _currentProject.value.clips.filterNot { it.id == clipId }
        updateProject(_currentProject.value.copy(clips = updated))
        if (_selectedClipId.value == clipId) {
            _selectedClipId.value = updated.firstOrNull()?.id
        }
    }

    fun autoAnimateAllClips() {
        val motions = PhotoMotionPreset.entries.filter { it != PhotoMotionPreset.STATIC }
        val transitions = NewsTransition.entries.filter { it != NewsTransition.HARD_CUT }
        val updated = _currentProject.value.clips.mapIndexed { idx, clip ->
            clip.copy(
                motionPreset = if (clip.type == ClipType.PHOTO) motions[idx % motions.size] else PhotoMotionPreset.STATIC,
                transitionOut = transitions[idx % transitions.size]
            )
        }
        updateProject(_currentProject.value.copy(clips = updated))
    }

    fun applyFitModeToAll(mode: FitMode) {
        val updated = _currentProject.value.clips.map { it.copy(fitMode = mode) }
        updateProject(_currentProject.value.copy(clips = updated))
    }

    fun applyFilterToAll(filter: NewsFilter) {
        val updated = _currentProject.value.clips.map { it.copy(filter = filter) }
        updateProject(_currentProject.value.copy(clips = updated))
    }

    fun fitClipDurationsToVoiceover() {
        val project = _currentProject.value
        val voDur = project.audio.voiceoverDurationMs
        if (voDur <= 1500L || project.clips.isEmpty()) return
        val perClip = (voDur / project.clips.size).coerceIn(1500L, 15000L)
        val updated = project.clips.map { clip ->
            if (clip.type == ClipType.PHOTO) clip.copy(durationMs = perClip) else clip
        }
        updateProject(project.copy(clips = updated))
    }

    fun applyTemplateToCurrentProject(template: NewsTemplate) {
        val p = _currentProject.value
        val updatedClips = p.clips.mapIndexed { idx, clip ->
            clip.copy(
                motionPreset = if (clip.type == ClipType.PHOTO) {
                    template.defaultMotionCycle[idx % template.defaultMotionCycle.size]
                } else {
                    PhotoMotionPreset.STATIC
                },
                transitionOut = template.defaultTransitionCycle[idx % template.defaultTransitionCycle.size],
                filter = template.defaultFilter
            )
        }
        updateProject(
            p.copy(
                templateId = template.id,
                aspectRatio = template.aspectRatio,
                primaryColorHex = template.primaryColorHex,
                accentColorHex = template.accentColorHex,
                lowerThirdStyle = template.lowerThirdStyle,
                liveBadgeLabel = template.defaultBadgeLabel,
                clips = updatedClips,
                audio = if (p.audio.bgmUri == null) {
                    p.audio.copy(bgmPresetId = template.defaultBgmPresetId)
                } else {
                    p.audio
                }
            )
        )
    }

    fun updateAspectRatio(ratio: AspectRatioOption) {
        updateProject(_currentProject.value.copy(aspectRatio = ratio))
    }

    fun updateNewsText(
        title: String = _currentProject.value.title,
        headline: String = _currentProject.value.headlineText,
        subHeadline: String = _currentProject.value.subHeadlineText,
        ticker: String = _currentProject.value.tickerText,
        sourceCredit: String = _currentProject.value.sourceCredit,
        liveBadgeLabel: String = _currentProject.value.liveBadgeLabel,
        showLiveBadge: Boolean = _currentProject.value.showLiveBadge,
        showLowerThird: Boolean = _currentProject.value.showLowerThird,
        showTicker: Boolean = _currentProject.value.showTicker,
        lowerThirdStyle: LowerThirdStyle = _currentProject.value.lowerThirdStyle
    ) {
        updateProject(
            _currentProject.value.copy(
                title = title,
                headlineText = headline,
                subHeadlineText = subHeadline,
                tickerText = ticker,
                sourceCredit = sourceCredit,
                liveBadgeLabel = liveBadgeLabel,
                showLiveBadge = showLiveBadge,
                showLowerThird = showLowerThird,
                showTicker = showTicker,
                lowerThirdStyle = lowerThirdStyle
            ),
            recordUndo = false
        )
    }

    fun updateScriptText(script: String) {
        updateProject(_currentProject.value.copy(scriptText = script), recordUndo = false)
    }

    fun updateContentStyle(style: AutoContentStyle) {
        updateProject(_currentProject.value.copy(contentStyle = style))
    }

    fun toggleProgressBar(enabled: Boolean) {
        updateProject(_currentProject.value.copy(showProgressBar = enabled))
    }

    fun sendScriptToTickerAndHeadline() {
        val raw = _currentProject.value.scriptText.trim()
        if (raw.isBlank()) return
        val firstSentence = raw.split(Regex("[.।!?\\n]")).firstOrNull { it.isNotBlank() }?.trim() ?: raw
        val tickerStr = raw.replace('\n', ' ').trim() + " • "
        updateProject(
            _currentProject.value.copy(
                headlineText = firstSentence.take(90),
                tickerText = tickerStr,
                showLowerThird = true,
                showTicker = true
            )
        )
    }

    fun addTextOverlay(text: String, style: OverlayStyle, yNorm: Float = 0.25f) {
        if (text.isBlank()) return
        val total = _currentProject.value.totalDurationMs.coerceAtLeast(5000L)
        val item = TextOverlayItem(
            text = text.trim(),
            startMs = _playheadMs.value.coerceAtMost(total - 1000L),
            endMs = (_playheadMs.value + 4000L).coerceAtMost(total),
            yNorm = yNorm,
            style = style
        )
        updateProject(_currentProject.value.copy(textOverlays = _currentProject.value.textOverlays + item))
    }

    fun removeTextOverlay(id: String) {
        updateProject(
            _currentProject.value.copy(
                textOverlays = _currentProject.value.textOverlays.filterNot { it.id == id }
            )
        )
    }

    fun importSrtUri(uri: Uri, onResult: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val cues = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                    SrtParser.parse(reader.readText())
                } ?: emptyList()
            }.getOrDefault(emptyList())

            if (cues.isEmpty()) {
                onResult(0)
                return@launch
            }

            val name = queryDisplayName(uri) ?: "subtitles.srt"
            val currentSub = _currentProject.value.subtitles
            updateProject(
                _currentProject.value.copy(
                    subtitles = currentSub.copy(
                        enabled = true,
                        fileName = name,
                        cues = cues
                    )
                )
            )
            cues.firstOrNull()?.let { firstCue ->
                seekTo(firstCue.startMs)
            }
            onResult(cues.size)
        }
    }

    fun loadSampleBengaliSrt() {
        val sampleCues = listOf(
            SubtitleCue(
                index = 1,
                startMs = 0L,
                endMs = 3000L,
                text = "ঢাকার শাহজালাল আন্তর্জাতিক বিমানবন্দরে"
            ),
            SubtitleCue(
                index = 2,
                startMs = 3000L,
                endMs = 6000L,
                text = "নতুন ডিজিটাল ব্রডকাস্ট সিস্টেম চালু হয়েছে"
            ),
            SubtitleCue(
                index = 3,
                startMs = 6000L,
                endMs = 9500L,
                text = "বিস্তারিত দেখুন আমাদের বিশেষ প্রতিবেদনে"
            )
        )
        val currentSub = _currentProject.value.subtitles
        updateProject(
            _currentProject.value.copy(
                subtitles = currentSub.copy(
                    enabled = true,
                    fileName = "Sample_Bangla_News.srt",
                    cues = sampleCues
                )
            )
        )
        seekTo(500L)
    }

    fun updateSubtitleConfig(recordUndo: Boolean = true, transform: (SubtitleStyleConfig) -> SubtitleStyleConfig) {
        val updated = transform(_currentProject.value.subtitles)
        updateProject(_currentProject.value.copy(subtitles = updated), recordUndo = recordUndo)
    }

    fun applySubtitlePreset(preset: SubtitlePresetStyle) {
        updateSubtitleConfig { sub ->
            sub.copy(
                enabled = true,
                preset = preset,
                textColorArgb = preset.defaultTextArgb,
                highlightColorArgb = preset.defaultHighlightArgb,
                strokeColorArgb = preset.defaultStrokeArgb
            )
        }
    }

    fun clearSubtitles() {
        updateSubtitleConfig { sub ->
            sub.copy(fileName = "", cues = emptyList())
        }
    }

    fun addAnimatedSticker(kind: AnimatedStickerKind) {
        val project = _currentProject.value
        val start = _playheadMs.value.coerceAtLeast(0L)
        val total = project.totalDurationMs.coerceAtLeast(4000L)
        val end = (start + 3500L).coerceAtLeast(start + 1200L).coerceAtMost(maxOf(total, start + 3500L))
        val item = AnimatedStickerItem(
            kind = kind,
            label = kind.bnTitle,
            startMs = start,
            endMs = end,
            motion = kind.defaultMotion
        )
        updateProject(project.copy(animatedStickers = project.animatedStickers + item))
    }

    fun addCatalogSticker(entry: StickerCatalogEntry) {
        val project = _currentProject.value
        if (entry.category == StickerCategory.BACKGROUNDS &&
            entry.badgeStyle == StickerBadgeStyle.SCENE_BACKDROP_TILE &&
            entry.sceneBgTheme.isNotBlank()
        ) {
            val selId = _selectedClipId.value
            val selClip = project.clips.firstOrNull { it.id == selId }
            if (selClip != null && selClip.type == ClipType.ANIMATED_SCENE) {
                val updated = project.clips.map {
                    if (it.id == selClip.id) {
                        it.copy(
                            uri = "scene://${entry.sceneBgTheme}",
                            title = entry.bnTitle,
                            sceneThemeId = entry.sceneBgTheme
                        )
                    } else {
                        it
                    }
                }
                updateProject(project.copy(clips = updated))
                return
            }
            val sceneClip = MediaClip(
                uri = "scene://${entry.sceneBgTheme}",
                type = ClipType.ANIMATED_SCENE,
                title = entry.bnTitle,
                durationMs = 3500L,
                sourceDurationMs = 3500L,
                trimStartMs = 0L,
                trimEndMs = 3500L,
                motionPreset = PhotoMotionPreset.ZOOM_IN,
                transitionOut = NewsTransition.FLASH_WHITE,
                filter = NewsFilter.BROADCAST_CRISP,
                sceneThemeId = entry.sceneBgTheme
            )
            updateProject(project.copy(clips = project.clips + sceneClip))
            _selectedClipId.value = sceneClip.id
            return
        }

        val start = _playheadMs.value.coerceAtLeast(0L)
        val total = project.totalDurationMs.coerceAtLeast(4000L)
        val end = (start + 3500L).coerceAtLeast(start + 1200L).coerceAtMost(maxOf(total, start + 3500L))
        val item = AnimatedStickerItem(
            kind = entry.baseKind,
            catalogId = entry.id,
            label = entry.bnTitle,
            startMs = start,
            endMs = end,
            motion = entry.motion
        )
        updateProject(project.copy(animatedStickers = project.animatedStickers + item))
        viewModelScope.launch {
            prefs.recordRecentCatalogId(entry.id)
        }
    }

    fun addCustomGifSticker(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val project = _currentProject.value
        val start = _playheadMs.value.coerceAtLeast(0L)
        val name = queryDisplayName(uri) ?: "GIF Sticker"
        val item = AnimatedStickerItem(
            kind = AnimatedStickerKind.BREAKING_SIREN,
            customGifUri = uri.toString(),
            label = name,
            startMs = start,
            endMs = start + 4000L
        )
        updateProject(project.copy(animatedStickers = project.animatedStickers + item))
    }

    fun updateAnimatedSticker(
        stickerId: String,
        recordUndo: Boolean = true,
        transform: (AnimatedStickerItem) -> AnimatedStickerItem
    ) {
        val updated = _currentProject.value.animatedStickers.map {
            if (it.id == stickerId) transform(it) else it
        }
        updateProject(_currentProject.value.copy(animatedStickers = updated), recordUndo = recordUndo)
    }

    fun removeAnimatedSticker(stickerId: String) {
        updateProject(
            _currentProject.value.copy(
                animatedStickers = _currentProject.value.animatedStickers.filterNot { it.id == stickerId }
            )
        )
    }

    fun clearAllAnimatedStickers() {
        updateProject(_currentProject.value.copy(animatedStickers = emptyList()))
    }

    fun duplicateAnimatedSticker(stickerId: String) {
        val project = _currentProject.value
        val src = project.animatedStickers.firstOrNull { it.id == stickerId } ?: return
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            xNorm = (src.xNorm + 0.06f).coerceIn(0.14f, 0.86f),
            yNorm = (src.yNorm + 0.05f).coerceIn(0.16f, 0.78f)
        )
        updateProject(project.copy(animatedStickers = project.animatedStickers + copy))
    }

    fun shuffleAllStickerCardStyles() {
        val project = _currentProject.value
        if (project.animatedStickers.isEmpty()) return
        val premiumCycle = listOf(
            MotionCardStyle.LUXURY_GOLD_CARD,
            MotionCardStyle.NEON_GLASS_HOLO,
            MotionCardStyle.GLASS_PHOTO_CARD,
            MotionCardStyle.CYBER_KINETIC_CARD,
            MotionCardStyle.DOC_CHRONICLE_CARD,
            MotionCardStyle.EDITORIAL_FRAME
        )
        val updated = project.animatedStickers.mapIndexed { idx, st ->
            if (st.customGifUri == null) {
                st.copy(motionCardStyle = premiumCycle[idx % premiumCycle.size])
            } else {
                st
            }
        }
        updateProject(project.copy(animatedStickers = updated))
    }

    fun toggleFavoriteCatalogItem(catalogId: String) {
        viewModelScope.launch {
            prefs.toggleFavoriteCatalogId(catalogId)
        }
    }

    fun generateAutoStoryboard(replaceClips: Boolean, useSampleIfEmpty: Boolean = false): Int {
        val project = _currentProject.value
        val template = NewsTemplateCatalog.getById(project.templateId)

        val workingProject = if (
            useSampleIfEmpty &&
            project.subtitles.cues.isEmpty() &&
            project.scriptText.isBlank()
        ) {
            val sampleScript = """
                00:00 - 00:03 মহাসড়কে সড়ক দুর্ঘটনায় আহত ও নিহতের ঘটনায় শোক
                00:03 - 00:06 বিদ্যুৎ ও গ্যাস সরবরাহ স্বাভাবিক করতে সরকারের নতুন নির্দেশ
                00:06 - 00:09 বাজারে নিত্যপণ্য ও শেয়ারের চার্ট নিয়ে নতুন প্রতিবেদন
                00:09 - 00:12 সরকারি চাকরি নিয়োগ ও স্মার্ট এনআইডি কার্ড বিতরণ শুরু
                00:12 - 00:15 ইসলামিক ফাউন্ডেশন ও মসজিদে বিশেষ দোয়া মাহফিল
                00:15 - 00:18 স্থানীয় পর্যায়ক্রমিক সমীক্ষার বিশেষ অধ্যায় উন্মোচন
            """.trimIndent()
            project.copy(scriptText = sampleScript)
        } else {
            project
        }

        val isAutoOrEmptySubs = workingProject.subtitles.cues.isEmpty() ||
            workingProject.subtitles.fileName.startsWith("Auto_")
        val cues = if (workingProject.scriptText.isNotBlank() && isAutoOrEmptySubs) {
            OfflineStoryboardEngine.buildCuesFromProject(
                workingProject.copy(subtitles = workingProject.subtitles.copy(cues = emptyList()))
            )
        } else {
            OfflineStoryboardEngine.buildCuesFromProject(workingProject)
        }
        if (cues.isEmpty()) return 0

        val generated = OfflineStoryboardEngine.generateStoryboard(
            cues = cues,
            transitionCycle = template.defaultTransitionCycle,
            documentaryMode = false,
            contentStyle = workingProject.contentStyle
        )

        val finalClips = if (replaceClips || workingProject.clips.isEmpty()) {
            generated.sceneClips
        } else {
            workingProject.clips
        }

        val finalOverlays = if (replaceClips || workingProject.textOverlays.isEmpty()) {
            generated.textOverlays
        } else {
            workingProject.textOverlays
        }

        val updatedSubtitles = if (isAutoOrEmptySubs) {
            workingProject.subtitles.copy(
                enabled = true,
                fileName = "Auto_Script_Captions",
                preset = generated.recommendedSubPreset,
                animation = generated.recommendedSubAnim,
                textColorArgb = generated.recommendedSubPreset.defaultTextArgb,
                highlightColorArgb = generated.recommendedSubPreset.defaultHighlightArgb,
                strokeColorArgb = generated.recommendedSubPreset.defaultStrokeArgb,
                cues = generated.cues
            )
        } else {
            workingProject.subtitles
        }

        updateProject(
            workingProject.copy(
                clips = finalClips,
                animatedStickers = generated.stickers,
                textOverlays = finalOverlays,
                subtitles = updatedSubtitles
            )
        )
        _selectedClipId.value = finalClips.firstOrNull()?.id
        seekTo(300L)
        return generated.stickers.size
    }

    fun generateAutoDocumentaryReel(replaceClips: Boolean = true): Int {
        val project = _currentProject.value
        val template = NewsTemplateCatalog.getById(project.templateId)

        val workingProject = if (project.subtitles.cues.isEmpty() && project.scriptText.isBlank()) {
            val docScript = """
                00:00 - 00:03 বান্দরবানের সীমান্তে সশস্ত্র গোষ্ঠীর সঙ্গে গোলাগুলি ও ম্যাপ রুট বিশ্লেষণ
                00:03 - 00:06 হেলিকপ্টারে মরদেহ গ্রামে পৌঁছানোর পর স্বজনদের আহাজারি ও শোক
                00:06 - 00:09 সীমান্ত সড়ক নির্মাণ প্রকল্পে অতর্কিত হামলা পূর্বপরিকল্পিত ছিল
                00:09 - 00:12 হামলাকারীর পরিচয় এখনো জানা যায়নি তবে সেনাবাহিনী ও বিজিবি টহল চলছে
                00:12 - 00:15 দেশের সার্বভৌমত্ব ও ন্যায়বিচারের দাবিতে রাষ্ট্রীয় মর্যাদায় শ্রদ্ধাঞ্জলি
            """.trimIndent()
            project.copy(scriptText = docScript)
        } else {
            project
        }

        val isAutoOrEmptySubs = workingProject.subtitles.cues.isEmpty() ||
            workingProject.subtitles.fileName.startsWith("Auto_")
        val cues = if (workingProject.scriptText.isNotBlank() && isAutoOrEmptySubs) {
            OfflineStoryboardEngine.buildCuesFromProject(
                workingProject.copy(subtitles = workingProject.subtitles.copy(cues = emptyList()))
            )
        } else {
            OfflineStoryboardEngine.buildCuesFromProject(workingProject)
        }
        if (cues.isEmpty()) return 0

        val effectiveStyle = if (workingProject.contentStyle == AutoContentStyle.AUTO_DETECT) {
            AutoContentStyle.DOCUMENTARY
        } else {
            workingProject.contentStyle
        }
        val generated = OfflineStoryboardEngine.generateStoryboard(
            cues = cues,
            transitionCycle = template.defaultTransitionCycle,
            documentaryMode = true,
            contentStyle = effectiveStyle
        )

        val finalClips = if (replaceClips || workingProject.clips.isEmpty()) {
            generated.sceneClips
        } else {
            workingProject.clips
        }

        val finalOverlays = if (replaceClips || workingProject.textOverlays.isEmpty()) {
            generated.textOverlays
        } else {
            workingProject.textOverlays
        }

        val targetPreset = generated.recommendedSubPreset
        val docSub = workingProject.subtitles.copy(
            enabled = true,
            fileName = workingProject.subtitles.fileName.ifBlank { "Auto_Doc_Captions" },
            preset = targetPreset,
            animation = generated.recommendedSubAnim,
            lineMode = if (targetPreset.isMultilinePreferred) SubtitleLineMode.MULTILINE else workingProject.subtitles.lineMode,
            yNorm = 0.78f,
            textColorArgb = targetPreset.defaultTextArgb,
            highlightColorArgb = targetPreset.defaultHighlightArgb,
            strokeColorArgb = targetPreset.defaultStrokeArgb,
            cues = if (isAutoOrEmptySubs) generated.cues else workingProject.subtitles.cues
        )

        val targetAspectRatio = if (workingProject.clips.isEmpty()) {
            AspectRatioOption.RATIO_9_16
        } else {
            workingProject.aspectRatio
        }

        updateProject(
            workingProject.copy(
                aspectRatio = targetAspectRatio,
                showLowerThird = false,
                showTicker = false,
                showLiveBadge = false,
                clips = finalClips,
                animatedStickers = generated.stickers,
                textOverlays = finalOverlays,
                subtitles = docSub
            )
        )
        _selectedClipId.value = finalClips.firstOrNull()?.id
        seekTo(300L)
        return generated.stickers.size
    }

    fun setVoiceoverUri(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val dur = bitmapLoader.probeAudioDurationMs(uri)
        val name = queryDisplayName(uri) ?: "Voiceover Audio"
        val p = _currentProject.value
        updateProject(
            p.copy(
                audio = p.audio.copy(
                    voiceoverUri = uri.toString(),
                    voiceoverName = name,
                    voiceoverDurationMs = dur
                )
            )
        )
    }

    fun clearVoiceover() {
        val p = _currentProject.value
        updateProject(
            p.copy(
                audio = p.audio.copy(voiceoverUri = null, voiceoverName = "", voiceoverDurationMs = 0L)
            )
        )
    }

    fun setBgmUri(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name = queryDisplayName(uri) ?: "Background Music"
        val p = _currentProject.value
        updateProject(
            p.copy(
                audio = p.audio.copy(
                    bgmUri = uri.toString(),
                    bgmName = name,
                    bgmPresetId = null
                )
            )
        )
    }

    fun selectBgmPreset(presetId: String?) {
        val p = _currentProject.value
        updateProject(
            p.copy(
                audio = p.audio.copy(
                    bgmUri = null,
                    bgmName = presetId ?: "",
                    bgmPresetId = presetId
                )
            )
        )
    }

    fun updateAudioOptions(
        voiceoverVolume: Float = _currentProject.value.audio.voiceoverVolume,
        bgmVolume: Float = _currentProject.value.audio.bgmVolume,
        autoDucking: Boolean = _currentProject.value.audio.autoDucking,
        voiceBoost: Boolean = _currentProject.value.audio.voiceBoost,
        sfxOnTransitions: Boolean = _currentProject.value.audio.sfxOnTransitions
    ) {
        val p = _currentProject.value
        updateProject(
            p.copy(
                audio = p.audio.copy(
                    voiceoverVolume = voiceoverVolume,
                    bgmVolume = bgmVolume,
                    autoDucking = autoDucking,
                    voiceBoost = voiceBoost,
                    sfxOnTransitions = sfxOnTransitions
                )
            ),
            recordUndo = false
        )
    }

    fun startVoiceoverRecording() {
        pause()
        val started = voiceRecorder.startRecording()
        if (started != null) {
            _isRecordingVoiceover.value = true
            _recordingSeconds.value = 0
            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                while (isActive && _isRecordingVoiceover.value) {
                    delay(1000L)
                    _recordingSeconds.value += 1
                }
            }
        }
    }

    fun stopVoiceoverRecording() {
        recordingTimerJob?.cancel()
        _isRecordingVoiceover.value = false
        val file = voiceRecorder.stopRecording() ?: return
        val uri = Uri.fromFile(file)
        val dur = bitmapLoader.probeAudioDurationMs(uri).coerceAtLeast(_recordingSeconds.value * 1000L)
        val p = _currentProject.value
        updateProject(
            p.copy(
                audio = p.audio.copy(
                    voiceoverUri = uri.toString(),
                    voiceoverName = "Recorded Script (${_recordingSeconds.value}s)",
                    voiceoverDurationMs = dur
                )
            )
        )
    }

    fun saveBgmAsDefault() {
        viewModelScope.launch {
            val audio = _currentProject.value.audio
            val persistedUri = audio.bgmUri?.let { raw ->
                if (raw.startsWith("content://")) {
                    persistAssetToDefaults(Uri.parse(raw), "default_bgm", "mp3") ?: raw
                } else {
                    raw
                }
            }
            val savedAudio = audio.copy(bgmUri = persistedUri)
            if (persistedUri != audio.bgmUri) {
                updateProject(_currentProject.value.copy(audio = savedAudio), recordUndo = false)
            }
            prefs.saveDefaultBgm(savedAudio, enabled = true)
        }
    }

    fun toggleDefaultBgmEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDefaultBgmEnabled(enabled)
        }
    }

    fun clearDefaultBgm() {
        viewModelScope.launch {
            deleteDefaultFilesWithPrefix("default_bgm")
            prefs.clearDefaultBgm()
        }
    }

    fun updateLogoConfig(recordUndo: Boolean = true, transform: (LogoConfig) -> LogoConfig) {
        val updatedLogo = transform(_currentProject.value.logo)
        updateProject(_currentProject.value.copy(logo = updatedLogo), recordUndo = recordUndo)
    }

    fun setCustomLogoUri(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        updateLogoConfig { it.copy(enabled = true, customUri = uri.toString()) }
    }

    fun saveLogoAsDefault() {
        viewModelScope.launch {
            val logo = _currentProject.value.logo
            val persistedUri = logo.customUri?.let { raw ->
                if (raw.startsWith("content://")) {
                    val mime = context.contentResolver.getType(Uri.parse(raw)) ?: ""
                    val ext = if (mime.contains("gif", ignoreCase = true)) "gif" else "png"
                    persistAssetToDefaults(Uri.parse(raw), "default_logo", ext) ?: raw
                } else {
                    raw
                }
            }
            val finalLogo = logo.copy(customUri = persistedUri)
            if (persistedUri != logo.customUri) {
                updateProject(_currentProject.value.copy(logo = finalLogo), recordUndo = false)
            }
            prefs.saveDefaultLogo(finalLogo)
        }
    }

    fun clearDefaultLogo() {
        viewModelScope.launch {
            deleteDefaultFilesWithPrefix("default_logo")
            prefs.clearDefaultLogo()
            updateLogoConfig {
                it.copy(
                    enabled = true,
                    customUri = null,
                    channelTag = "",
                    position = com.example.model.LogoPosition.TOP_RIGHT,
                    sizePercent = 0.13f,
                    opacity = 0.92f,
                    animatedPulse = true
                )
            }
        }
    }

    private suspend fun persistAssetToDefaults(uri: Uri, prefix: String, fallbackExt: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "defaults").apply { mkdirs() }
                deleteDefaultFilesWithPrefix(prefix)
                val dispName = queryDisplayName(uri) ?: ""
                val ext = dispName.substringAfterLast('.', "").lowercase()
                    .takeIf { it.length in 2..5 && it.all { ch -> ch.isLetterOrDigit() } }
                    ?: fallbackExt
                val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                } ?: return@withContext null
                Uri.fromFile(dest).toString()
            }.getOrNull()
        }

    private fun deleteDefaultFilesWithPrefix(prefix: String) {
        val dir = File(context.filesDir, "defaults")
        if (dir.exists()) {
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith(prefix)) {
                    f.delete()
                }
            }
        }
    }

    fun setDefaultResolution(res: ExportResolution) {
        viewModelScope.launch {
            prefs.saveDefaultResolution(res)
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pause() else play()
    }

    fun play() {
        val total = _currentProject.value.totalDurationMs.coerceAtLeast(1000L)
        if (_playheadMs.value >= total - 50L) {
            _playheadMs.value = 0L
        }
        _isPlaying.value = true
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive && _isPlaying.value) {
                val now = System.currentTimeMillis()
                val dt = (now - lastTick).coerceIn(1L, 80L)
                lastTick = now
                val next = _playheadMs.value + dt
                val maxDur = _currentProject.value.totalDurationMs.coerceAtLeast(1000L)
                if (next >= maxDur) {
                    _playheadMs.value = 0L
                    pause()
                    break
                } else {
                    _playheadMs.value = next
                    previewAudio.syncAndPlay(_currentProject.value, next)
                }
                delay(33L)
            }
        }
    }

    fun pause() {
        _isPlaying.value = false
        playbackJob?.cancel()
        previewAudio.pause()
    }

    fun seekTo(ms: Long) {
        val maxDur = _currentProject.value.totalDurationMs.coerceAtLeast(1000L)
        _playheadMs.value = ms.coerceIn(0L, maxDur)
        if (_isPlaying.value) {
            previewAudio.syncAndPlay(_currentProject.value, _playheadMs.value, forceSync = true)
        }
    }

    fun startExport(resolution: ExportResolution) {
        pause()
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _exportState.value = ExportUiState.Running(ExportProgress(0.01f, "Preparing export..."))
            try {
                val result = exporter.export(_currentProject.value, resolution) { prog ->
                    _exportState.value = ExportUiState.Running(prog)
                }
                _exportState.value = ExportUiState.Success(result)
            } catch (t: Throwable) {
                _exportState.value = ExportUiState.Error(t.message ?: "Export failed")
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _exportState.value = ExportUiState.Idle
    }

    fun dismissExportDialog() {
        _exportState.value = ExportUiState.Idle
    }

    private fun updateProject(updated: NewsProject, recordUndo: Boolean = true) {
        hasUserEdited = true
        if (recordUndo && updated != _currentProject.value) {
            undoStack.addLast(_currentProject.value)
            if (undoStack.size > 20) undoStack.removeFirst()
            redoStack.clear()
            syncHistoryFlags()
        }
        _currentProject.value = updated
        scheduleAutoSave(updated)
    }

    private fun scheduleAutoSave(project: NewsProject) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(650L)
            repository.saveProject(project)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    override fun onCleared() {
        super.onCleared()
        playbackJob?.cancel()
        recordingTimerJob?.cancel()
        previewAudio.release()
        voiceRecorder.stopRecording()
        bitmapLoader.clearCache()
    }
}
