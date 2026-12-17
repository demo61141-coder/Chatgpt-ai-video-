package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.model.NewsTemplateCatalog
import com.example.ui.EditorScreen
import com.example.ui.HomeScreen
import com.example.ui.TemplatesScreen
import com.example.ui.theme.NewsCutTheme
import com.example.viewmodel.NewsEditorViewModel
import java.io.File

private const val ROUTE_HOME = "home"
private const val ROUTE_TEMPLATES = "templates"
private const val ROUTE_EDITOR = "editor"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            NewsCutTheme {
                NewsCutApp()
            }
        }
    }
}

@Composable
fun NewsCutApp(vm: NewsEditorViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()

    val savedProjects by vm.savedProjects.collectAsStateWithLifecycle()
    val settings by vm.studioSettings.collectAsStateWithLifecycle()
    val currentProject by vm.currentProject.collectAsStateWithLifecycle()
    val selectedClipId by vm.selectedClipId.collectAsStateWithLifecycle()
    val activeTab by vm.activeToolTab.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val isRecording by vm.isRecordingVoiceover.collectAsStateWithLifecycle()
    val recordingSec by vm.recordingSeconds.collectAsStateWithLifecycle()
    val exportState by vm.exportState.collectAsStateWithLifecycle()

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.addVisualMediaUris(uris)
            if (navController.currentDestination?.route != ROUTE_EDITOR) {
                navController.navigate(ROUTE_EDITOR)
            }
        }
    }

    val voiceoverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { vm.setVoiceoverUri(it) }
    }

    val bgmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { vm.setBgmUri(it) }
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { vm.setCustomLogoUri(it) }
    }

    val srtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            vm.importSrtUri(it) { count ->
                val msg = if (count > 0) {
                    "$count SRT subtitle cues imported!"
                } else {
                    "Could not read .srt timestamps. Please pick a valid UTF-8 .srt file."
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val gifStickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { vm.addCustomGifSticker(it) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startVoiceoverRecording()
        } else {
            Toast.makeText(
                context,
                "Microphone permission needed to record voiceover. You can still upload audio files.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun launchMediaPicker() {
        mediaPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    fun resolveVideoUri(galleryUri: Uri?, cacheFile: File): Uri {
        return galleryUri ?: FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )
    }

    fun playExportedVideo(galleryUri: Uri?, cacheFile: File) {
        val uri = resolveVideoUri(galleryUri, cacheFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Saved in Gallery: Movies/NewsCut", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareExportedVideo(galleryUri: Uri?, cacheFile: File) {
        val shareUri = resolveVideoUri(galleryUri, cacheFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share News Video"))
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                projects = savedProjects,
                settings = settings,
                onCreateNewFromMedia = {
                    vm.startNewProjectFromTemplate(NewsTemplateCatalog.templates.first(), includeSampleMedia = false)
                    navController.navigate(ROUTE_EDITOR)
                    launchMediaPicker()
                },
                onQuickSampleProject = {
                    vm.createQuickSampleNewsProject()
                    navController.navigate(ROUTE_EDITOR)
                },
                onAutoDocumentaryProject = {
                    vm.startNewProjectFromTemplate(NewsTemplateCatalog.getById("breaking_24"), includeSampleMedia = false)
                    val count = vm.generateAutoDocumentaryReel(replaceClips = true)
                    Toast.makeText(context, "$count documentary visuals generated offline!", Toast.LENGTH_SHORT).show()
                    navController.navigate(ROUTE_EDITOR)
                },
                onOpenTemplateGallery = {
                    navController.navigate(ROUTE_TEMPLATES)
                },
                onSelectTemplate = { template ->
                    vm.startNewProjectFromTemplate(template, includeSampleMedia = true)
                    navController.navigate(ROUTE_EDITOR)
                },
                onOpenProject = { project ->
                    vm.openProject(project)
                    navController.navigate(ROUTE_EDITOR)
                },
                onDeleteProject = { id ->
                    vm.deleteProject(id)
                }
            )
        }

        composable(ROUTE_TEMPLATES) {
            TemplatesScreen(
                onBack = { navController.popBackStack() },
                onSelectTemplate = { template ->
                    vm.startNewProjectFromTemplate(template, includeSampleMedia = true)
                    navController.navigate(ROUTE_EDITOR) {
                        popUpTo(ROUTE_HOME)
                    }
                }
            )
        }

        composable(ROUTE_EDITOR) {
            EditorScreen(
                project = currentProject,
                selectedClipId = selectedClipId,
                activeTab = activeTab,
                isPlaying = isPlaying,
                playheadFlow = vm.playheadMs,
                canUndo = canUndo,
                canRedo = canRedo,
                isRecordingVoiceover = isRecording,
                recordingSeconds = recordingSec,
                exportState = exportState,
                studioSettings = settings,
                bitmapLoader = vm.bitmapLoader,
                frameRenderer = vm.frameRenderer,
                onBack = {
                    vm.pause()
                    navController.popBackStack()
                },
                onUndo = vm::undo,
                onRedo = vm::redo,
                onSelectTab = vm::setActiveToolTab,
                onSelectClip = vm::selectClip,
                onTogglePlayPause = vm::togglePlayPause,
                onSeekTo = vm::seekTo,
                onPickMedia = { launchMediaPicker() },
                onAddSampleMedia = vm::addSamplePhotosToCurrentProject,
                onAutoDocumentaryReel = {
                    val count = vm.generateAutoDocumentaryReel(replaceClips = true)
                    Toast.makeText(context, "$count documentary animated visuals ready!", Toast.LENGTH_SHORT).show()
                },
                onAutoAnimateAll = vm::autoAnimateAllClips,
                onMoveClip = vm::moveClip,
                onUpdateClip = { clipId, transform -> vm.updateClip(clipId, true, transform) },
                onApplyFitModeAll = vm::applyFitModeToAll,
                onSplitClip = vm::splitClipAtPlayhead,
                onDuplicateClip = vm::duplicateClip,
                onDeleteClip = vm::removeClip,
                onUploadVoiceover = {
                    voiceoverPicker.launch(arrayOf("audio/*"))
                },
                onToggleRecordVoiceover = {
                    if (isRecording) {
                        vm.stopVoiceoverRecording()
                    } else {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            vm.startVoiceoverRecording()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                onClearVoiceover = vm::clearVoiceover,
                onFitClipsToVoiceover = vm::fitClipDurationsToVoiceover,
                onUpdateScript = vm::updateScriptText,
                onSelectContentStyle = vm::updateContentStyle,
                onSendScriptToTicker = vm::sendScriptToTickerAndHeadline,
                onUploadBgm = {
                    bgmPicker.launch(arrayOf("audio/*"))
                },
                onSelectBgmPreset = vm::selectBgmPreset,
                onUpdateAudioOptions = vm::updateAudioOptions,
                onSaveBgmAsDefault = vm::saveBgmAsDefault,
                onToggleDefaultBgmEnabled = vm::toggleDefaultBgmEnabled,
                onClearDefaultBgm = vm::clearDefaultBgm,
                onUpdateNewsText = { headline, subHeadline, ticker, sourceCredit, badgeLabel, showLiveBadge, showLowerThird, showTicker, style ->
                    vm.updateNewsText(
                        headline = headline,
                        subHeadline = subHeadline,
                        ticker = ticker,
                        sourceCredit = sourceCredit,
                        liveBadgeLabel = badgeLabel,
                        showLiveBadge = showLiveBadge,
                        showLowerThird = showLowerThird,
                        showTicker = showTicker,
                        lowerThirdStyle = style
                    )
                },
                onAddOverlay = vm::addTextOverlay,
                onRemoveOverlay = vm::removeTextOverlay,
                onToggleProgressBar = vm::toggleProgressBar,
                onUploadSrt = {
                    srtPicker.launch(arrayOf("*/*"))
                },
                onLoadSampleSrt = vm::loadSampleBengaliSrt,
                onClearSubtitles = vm::clearSubtitles,
                onSelectSubtitlePreset = vm::applySubtitlePreset,
                onUpdateSubtitleConfig = vm::updateSubtitleConfig,
                onAddSticker = vm::addAnimatedSticker,
                onAddCatalogSticker = vm::addCatalogSticker,
                onToggleFavoriteCatalogItem = vm::toggleFavoriteCatalogItem,
                onImportCustomGifSticker = {
                    gifStickerPicker.launch(arrayOf("image/gif", "image/*"))
                },
                onAutoGenerateScenes = {
                    val count = vm.generateAutoStoryboard(replaceClips = true, useSampleIfEmpty = true)
                    Toast.makeText(context, "$count animated scenes & stickers generated offline!", Toast.LENGTH_SHORT).show()
                },
                onAutoMatchStickersOnly = {
                    val count = vm.generateAutoStoryboard(replaceClips = false, useSampleIfEmpty = true)
                    Toast.makeText(context, "$count keyword-matched stickers added!", Toast.LENGTH_SHORT).show()
                },
                onUpdateSticker = vm::updateAnimatedSticker,
                onDuplicateSticker = vm::duplicateAnimatedSticker,
                onShuffleCardStyles = vm::shuffleAllStickerCardStyles,
                onRemoveSticker = vm::removeAnimatedSticker,
                onClearAllStickers = vm::clearAllAnimatedStickers,
                onApplyTemplate = vm::applyTemplateToCurrentProject,
                onChangeAspectRatio = vm::updateAspectRatio,
                onToggleLogo = { enabled -> vm.updateLogoConfig { it.copy(enabled = enabled) } },
                onPickCustomLogoOrGif = {
                    logoPicker.launch(arrayOf("image/*"))
                },
                onResetDefaultLogo = {
                    vm.updateLogoConfig { it.copy(enabled = true, customUri = null) }
                },
                onSetChannelTag = { tag ->
                    vm.updateLogoConfig(recordUndo = false) { it.copy(channelTag = tag) }
                },
                onSetLogoPosition = { pos -> vm.updateLogoConfig { it.copy(position = pos) } },
                onSetLogoSize = { size -> vm.updateLogoConfig(recordUndo = false) { it.copy(sizePercent = size) } },
                onSetLogoOpacity = { op -> vm.updateLogoConfig(recordUndo = false) { it.copy(opacity = op) } },
                onToggleLogoPulse = { pulse -> vm.updateLogoConfig { it.copy(animatedPulse = pulse) } },
                onSaveLogoAsDefault = vm::saveLogoAsDefault,
                onClearDefaultLogo = vm::clearDefaultLogo,
                onApplyFilterToAll = vm::applyFilterToAll,
                onOpenExportDialog = { vm.pause() },
                onStartExport = vm::startExport,
                onCancelExport = vm::cancelExport,
                onDismissExport = vm::dismissExportDialog,
                onPlayVideo = ::playExportedVideo,
                onShareVideo = ::shareExportedVideo
            )
        }
    }
}
