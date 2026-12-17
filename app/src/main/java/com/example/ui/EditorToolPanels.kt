package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudioSettings
import com.example.engine.BgmPresetCatalog
import com.example.model.AspectRatioOption
import com.example.model.AutoContentStyle
import com.example.model.ClipType
import com.example.model.ExportResolution
import com.example.model.FitMode
import com.example.model.LogoPosition
import com.example.model.LowerThirdStyle
import com.example.model.MediaClip
import com.example.model.NewsFilter
import com.example.model.NewsProject
import com.example.model.NewsTemplate
import com.example.model.NewsTemplateCatalog
import com.example.model.NewsTransition
import com.example.model.OverlayStyle
import com.example.model.PhotoMotionPreset
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.BreakingAmber
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.NewsCrimson
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ExportUiState

@Composable
fun ClipsToolPanel(
    project: NewsProject,
    selectedClip: MediaClip?,
    selectedIndex: Int,
    onAddMedia: () -> Unit,
    onAddSampleMedia: () -> Unit,
    onAutoDocumentaryReel: () -> Unit,
    onAutoAnimateAll: () -> Unit,
    onMoveClip: (Int, Int) -> Unit,
    onUpdateClip: (String, (MediaClip) -> MediaClip) -> Unit,
    onApplyFitModeAll: (FitMode) -> Unit,
    onSplitClip: (String) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddMedia,
                colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("add_media_clips_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Photos / Video", maxLines = 1)
            }

            OutlinedButton(
                onClick = onAutoAnimateAll,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BroadcastCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("auto_animate_all_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BroadcastCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Auto Animate", color = BroadcastCyan, maxLines = 1)
            }
        }

        if (project.clips.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAutoDocumentaryReel,
                    colors = ButtonDefaults.buttonColors(containerColor = BreakingAmber, contentColor = StudioBlack),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clips_doc_reel_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Doc Reel (No Footage)", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddSampleMedia,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("3 Sample Photos", maxLines = 1)
                }
            }
        }

        if (selectedClip != null) {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (selectedIndex > 0) onMoveClip(selectedIndex, selectedIndex - 1) },
                        enabled = selectedIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move clip left")
                    }
                    IconButton(
                        onClick = { if (selectedIndex < project.clips.lastIndex) onMoveClip(selectedIndex, selectedIndex + 1) },
                        enabled = selectedIndex < project.clips.lastIndex
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move clip right")
                    }
                    IconButton(onClick = { onSplitClip(selectedClip.id) }) {
                        Icon(Icons.Default.ContentCut, contentDescription = "Split clip")
                    }
                    IconButton(onClick = { onDuplicateClip(selectedClip.id) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate clip")
                    }
                    IconButton(onClick = { onDeleteClip(selectedClip.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete clip", tint = NewsCrimson)
                    }
                }
            }

            // Frame Fit Mode: Smart Auto-Fit prevents cropping when switching to 9:16 or 1:1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Frame Fit (No-Crop)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                TextButton(onClick = { onApplyFitModeAll(selectedClip.fitMode) }) {
                    Text("Apply All", color = BroadcastCyan)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FitMode.entries) { mode ->
                    FilterChip(
                        selected = selectedClip.fitMode == mode,
                        onClick = { onUpdateClip(selectedClip.id) { it.copy(fitMode = mode) } },
                        label = { Text(mode.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BroadcastCyan,
                            selectedLabelColor = StudioBlack
                        )
                    )
                }
            }

            // Duration slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Clip Duration", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text(
                    text = String.format("%.1fs", selectedClip.durationMs / 1000f),
                    style = MaterialTheme.typography.labelMedium,
                    color = BroadcastCyan
                )
            }
            Slider(
                value = selectedClip.durationMs.toFloat().coerceIn(1500f, 15000f),
                onValueChange = { ms ->
                    onUpdateClip(selectedClip.id) { it.copy(durationMs = ms.toLong()) }
                },
                valueRange = 1500f..15000f,
                colors = SliderDefaults.colors(thumbColor = NewsCrimson, activeTrackColor = NewsCrimson)
            )

            if (selectedClip.type == ClipType.PHOTO) {
                Text("Auto Photo Animation (10 Presets)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PhotoMotionPreset.entries) { motion ->
                        FilterChip(
                            selected = selectedClip.motionPreset == motion,
                            onClick = { onUpdateClip(selectedClip.id) { it.copy(motionPreset = motion) } },
                            label = { Text(motion.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroadcastCyan,
                                selectedLabelColor = StudioBlack
                            )
                        )
                    }
                }
            } else {
                Text("Video Speed", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                        FilterChip(
                            selected = selectedClip.speed == spd,
                            onClick = { onUpdateClip(selectedClip.id) { it.copy(speed = spd) } },
                            label = { Text("${spd}x") }
                        )
                    }
                }
            }

            Text("Transition to Next Clip (10 Presets)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NewsTransition.entries) { trans ->
                    FilterChip(
                        selected = selectedClip.transitionOut == trans,
                        onClick = { onUpdateClip(selectedClip.id) { it.copy(transitionOut = trans) } },
                        label = { Text(trans.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NewsCrimson,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun AudioToolPanel(
    project: NewsProject,
    studioSettings: StudioSettings,
    isRecording: Boolean,
    recordingSeconds: Int,
    onUploadVoiceover: () -> Unit,
    onToggleRecordVoiceover: () -> Unit,
    onClearVoiceover: () -> Unit,
    onFitClipsToVoiceover: () -> Unit,
    onUpdateScript: (String) -> Unit,
    onSelectContentStyle: (AutoContentStyle) -> Unit,
    onSendScriptToTicker: () -> Unit,
    onAutoGenerateScenes: () -> Unit,
    onAutoDocumentaryReel: () -> Unit,
    onUploadBgm: () -> Unit,
    onSelectBgmPreset: (String?) -> Unit,
    onUpdateAudioOptions: (Float, Float, Boolean, Boolean, Boolean) -> Unit,
    onSaveBgmAsDefault: () -> Unit,
    onToggleDefaultBgmEnabled: (Boolean) -> Unit,
    onClearDefaultBgm: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Teleprompter & Newspaper Script Card
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("News Script & Teleprompter", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                OutlinedTextField(
                    value = project.scriptText,
                    onValueChange = onUpdateScript,
                    label = { Text("Paste script or timestamps (e.g. 00:00 - 00:04 নদীতে লঞ্চ...)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isRecording && project.scriptText.isNotBlank()) {
                    val inf = rememberInfiniteTransition(label = "teleprompter")
                    val pulse by inf.animateFloat(
                        initialValue = 0.7f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing)),
                        label = "rec_pulse"
                    )
                    Surface(
                        color = StudioBlack,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NewsCrimson.copy(alpha = pulse))
                    ) {
                        Text(
                            text = project.scriptText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = BreakingAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AutoContentStyle.entries) { style ->
                        FilterChip(
                            selected = project.contentStyle == style,
                            onClick = { onSelectContentStyle(style) },
                            label = { Text(style.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroadcastCyan,
                                selectedLabelColor = StudioBlack
                            ),
                            modifier = Modifier.testTag("audio_style_${style.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAutoGenerateScenes,
                        colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("script_auto_motion_button")
                    ) {
                        Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto Motion", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onAutoDocumentaryReel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BreakingAmber.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("script_doc_reel_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BreakingAmber, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Doc Reel", color = BreakingAmber, maxLines = 1)
                    }
                }
                if (project.scriptText.isNotBlank()) {
                    OutlinedButton(
                        onClick = onSendScriptToTicker,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Copy Script to Headline & Ticker", color = BroadcastCyan)
                    }
                }
            }
        }

        // Voiceover Section
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = BroadcastCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("News Voiceover", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    if (!project.audio.voiceoverUri.isNullOrBlank()) {
                        IconButton(onClick = onClearVoiceover, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Remove voiceover", tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (!project.audio.voiceoverUri.isNullOrBlank()) {
                    Text(
                        text = "${project.audio.voiceoverName} (${formatMs(project.audio.voiceoverDurationMs)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BroadcastCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onUploadVoiceover,
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StudioBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_voiceover_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload Audio", maxLines = 1)
                    }

                    Button(
                        onClick = onToggleRecordVoiceover,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) NewsCrimson else StudioSurface,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("record_voiceover_button")
                    ) {
                        Icon(
                            if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRecording) "Stop (${recordingSeconds}s)" else "Record Mic", maxLines = 1)
                    }
                }

                if (!project.audio.voiceoverUri.isNullOrBlank() && project.clips.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onFitClipsToVoiceover,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BroadcastCyan.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = BroadcastCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Auto-Fit Photos to Voiceover Length", color = BroadcastCyan)
                    }
                }

                Text("Voiceover Volume: ${(project.audio.voiceoverVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Slider(
                    value = project.audio.voiceoverVolume,
                    onValueChange = {
                        onUpdateAudioOptions(
                            it, project.audio.bgmVolume, project.audio.autoDucking,
                            project.audio.voiceBoost, project.audio.sfxOnTransitions
                        )
                    },
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = BroadcastCyan, activeTrackColor = BroadcastCyan)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Voice Clarity Boost (Broadcast EQ)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Switch(
                        checked = project.audio.voiceBoost,
                        onCheckedChange = {
                            onUpdateAudioOptions(
                                project.audio.voiceoverVolume, project.audio.bgmVolume, project.audio.autoDucking,
                                it, project.audio.sfxOnTransitions
                            )
                        }
                    )
                }
            }
        }

        // Background Music & Transition SFX Section
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = BreakingAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Background Music & SFX", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Button(
                    onClick = onUploadBgm,
                    colors = ButtonDefaults.buttonColors(containerColor = BreakingAmber, contentColor = StudioBlack),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_bgm_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (!project.audio.bgmUri.isNullOrBlank()) "BGM: ${project.audio.bgmName}" else "Upload Custom Music File",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text("Or Built-In News Music Beds", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = project.audio.bgmUri == null && project.audio.bgmPresetId == null,
                            onClick = { onSelectBgmPreset(null) },
                            label = { Text("Mute BGM") }
                        )
                    }
                    items(BgmPresetCatalog.presets) { preset ->
                        FilterChip(
                            selected = project.audio.bgmUri == null && project.audio.bgmPresetId == preset.id,
                            onClick = { onSelectBgmPreset(preset.id) },
                            label = { Text(preset.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BreakingAmber,
                                selectedLabelColor = StudioBlack
                            )
                        )
                    }
                }

                Text("BGM Volume: ${(project.audio.bgmVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Slider(
                    value = project.audio.bgmVolume,
                    onValueChange = {
                        onUpdateAudioOptions(
                            project.audio.voiceoverVolume, it, project.audio.autoDucking,
                            project.audio.voiceBoost, project.audio.sfxOnTransitions
                        )
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = BreakingAmber, activeTrackColor = BreakingAmber)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Duck BGM on Voiceover", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("Lowers music while anchor speaks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = project.audio.autoDucking,
                        onCheckedChange = {
                            onUpdateAudioOptions(
                                project.audio.voiceoverVolume, project.audio.bgmVolume, it,
                                project.audio.voiceBoost, project.audio.sfxOnTransitions
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto Sound Effects (Whoosh, Pop, Chime, Alert)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text("Synced automatically with visuals, cuts & cards", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = project.audio.sfxOnTransitions,
                        onCheckedChange = {
                            onUpdateAudioOptions(
                                project.audio.voiceoverVolume, project.audio.bgmVolume, project.audio.autoDucking,
                                project.audio.voiceBoost, it
                            )
                        }
                    )
                }
            }
        }

        // Optional Persistent Default Background Music Card
        Surface(
            color = StudioSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BroadcastCyan.copy(alpha = 0.35f))
        ) {
            var bgmSavedBanner by remember { mutableStateOf(false) }
            val savedSummary = when {
                !studioSettings.defaultBgmUri.isNullOrBlank() -> "Saved: ${studioSettings.defaultBgmName.ifBlank { "Custom BGM" }}"
                studioSettings.defaultBgmPresetId != null -> "Saved Preset: ${studioSettings.defaultBgmPresetId}"
                else -> "Optional: save your current BGM for new videos"
            }

            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Load Saved Default BGM", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(savedSummary, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(
                        checked = studioSettings.defaultBgmEnabled,
                        onCheckedChange = onToggleDefaultBgmEnabled
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveBgmAsDefault()
                            bgmSavedBanner = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StudioBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_default_bgm_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bgmSavedBanner) "Default Saved!" else "Save as Default BGM", maxLines = 1)
                    }
                    if (studioSettings.defaultBgmEnabled || !studioSettings.defaultBgmUri.isNullOrBlank() || studioSettings.defaultBgmPresetId != null) {
                        OutlinedButton(
                            onClick = {
                                onClearDefaultBgm()
                                bgmSavedBanner = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NewsCrimson.copy(alpha = 0.6f))
                        ) {
                            Text("Clear", color = NewsCrimson, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextToolPanel(
    project: NewsProject,
    onUpdateNewsText: (
        headline: String,
        subHeadline: String,
        ticker: String,
        sourceCredit: String,
        badgeLabel: String,
        showLiveBadge: Boolean,
        showLowerThird: Boolean,
        showTicker: Boolean,
        style: LowerThirdStyle
    ) -> Unit,
    onAddOverlay: (String, OverlayStyle) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onToggleProgressBar: (Boolean) -> Unit
) {
    var showAddOverlayDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = project.headlineText,
            onValueChange = {
                onUpdateNewsText(
                    it, project.subHeadlineText, project.tickerText, project.sourceCredit,
                    project.liveBadgeLabel, project.showLiveBadge, project.showLowerThird,
                    project.showTicker, project.lowerThirdStyle
                )
            },
            label = { Text("Main News Headline (English / বাংলা)") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("headline_input")
        )

        OutlinedTextField(
            value = project.subHeadlineText,
            onValueChange = {
                onUpdateNewsText(
                    project.headlineText, it, project.tickerText, project.sourceCredit,
                    project.liveBadgeLabel, project.showLiveBadge, project.showLowerThird,
                    project.showTicker, project.lowerThirdStyle
                )
            },
            label = { Text("Sub-Headline / Reporter Desk") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = project.tickerText,
            onValueChange = {
                onUpdateNewsText(
                    project.headlineText, project.subHeadlineText, it, project.sourceCredit,
                    project.liveBadgeLabel, project.showLiveBadge, project.showLowerThird,
                    project.showTicker, project.lowerThirdStyle
                )
            },
            label = { Text("Scrolling Bottom Ticker") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = project.sourceCredit,
            onValueChange = {
                onUpdateNewsText(
                    project.headlineText, project.subHeadlineText, project.tickerText, it,
                    project.liveBadgeLabel, project.showLiveBadge, project.showLowerThird,
                    project.showTicker, project.lowerThirdStyle
                )
            },
            label = { Text("Photo/Video Source Credit (e.g. সূত্র: সংবাদ ডেস্ক)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Live Badge Tag", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("BREAKING", "LIVE", "EXCLUSIVE", "NEWS REEL", "সরাসরি")) { tag ->
                FilterChip(
                    selected = project.liveBadgeLabel == tag,
                    onClick = {
                        onUpdateNewsText(
                            project.headlineText, project.subHeadlineText, project.tickerText, project.sourceCredit,
                            tag, true, project.showLowerThird, project.showTicker, project.lowerThirdStyle
                        )
                    },
                    label = { Text(tag) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lower-Third Banner", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Switch(
                checked = project.showLowerThird,
                onCheckedChange = {
                    onUpdateNewsText(
                        project.headlineText, project.subHeadlineText, project.tickerText, project.sourceCredit,
                        project.liveBadgeLabel, project.showLiveBadge, it, project.showTicker, project.lowerThirdStyle
                    )
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Scrolling Ticker & LIVE Badge", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Switch(
                checked = project.showTicker && project.showLiveBadge,
                onCheckedChange = {
                    onUpdateNewsText(
                        project.headlineText, project.subHeadlineText, project.tickerText, project.sourceCredit,
                        project.liveBadgeLabel, it, project.showLowerThird, it, project.lowerThirdStyle
                    )
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Top Story Progress Bar", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Switch(
                checked = project.showProgressBar,
                onCheckedChange = onToggleProgressBar,
                modifier = Modifier.testTag("progress_bar_switch")
            )
        }

        Text("Lower-Third Style", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LowerThirdStyle.entries) { style ->
                FilterChip(
                    selected = project.lowerThirdStyle == style,
                    onClick = {
                        onUpdateNewsText(
                            project.headlineText, project.subHeadlineText, project.tickerText, project.sourceCredit,
                            project.liveBadgeLabel, project.showLiveBadge, project.showLowerThird, project.showTicker, style
                        )
                    },
                    label = { Text(style.label) }
                )
            }
        }

        Button(
            onClick = { showAddOverlayDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_text_overlay_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Floating Text Overlay")
        }

        if (project.textOverlays.isNotEmpty()) {
            project.textOverlays.forEach { item ->
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.text, color = TextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            Text("${formatMs(item.startMs)} - ${formatMs(item.endMs)}", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onRemoveOverlay(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete overlay", tint = NewsCrimson)
                        }
                    }
                }
            }
        }
    }

    if (showAddOverlayDialog) {
        var overlayText by remember { mutableStateOf("") }
        var overlayStyle by remember { mutableStateOf(OverlayStyle.RED_PILL) }
        AlertDialog(
            onDismissRequest = { showAddOverlayDialog = false },
            title = { Text("Add Text Overlay") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = overlayText,
                        onValueChange = { overlayText = it },
                        label = { Text("Overlay Caption (e.g. Dhaka Bureau / ঢাকা)") },
                        singleLine = true
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OverlayStyle.entries) { s ->
                            FilterChip(
                                selected = overlayStyle == s,
                                onClick = { overlayStyle = s },
                                label = { Text(s.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddOverlay(overlayText, overlayStyle)
                    showAddOverlayDialog = false
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddOverlayDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun TemplatesToolPanel(
    project: NewsProject,
    onApplyTemplate: (NewsTemplate) -> Unit,
    onChangeAspectRatio: (AspectRatioOption) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Video Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AspectRatioOption.entries.forEach { ratio ->
                FilterChip(
                    selected = project.aspectRatio == ratio,
                    onClick = { onChangeAspectRatio(ratio) },
                    label = { Text(ratio.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BroadcastCyan,
                        selectedLabelColor = StudioBlack
                    )
                )
            }
        }

        Text("12 News Templates (Instant Style Switch)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(NewsTemplateCatalog.templates, key = { it.id }) { tpl ->
                TemplatePreviewCard(
                    template = tpl,
                    onClick = { onApplyTemplate(tpl) },
                    modifier = Modifier.width(185.dp)
                )
            }
        }
    }
}

@Composable
fun LogoGifToolPanel(
    project: NewsProject,
    studioSettings: StudioSettings,
    onToggleLogo: (Boolean) -> Unit,
    onPickCustomLogoOrGif: () -> Unit,
    onResetDefaultLogo: () -> Unit,
    onSetChannelTag: (String) -> Unit,
    onSetPosition: (LogoPosition) -> Unit,
    onSetSize: (Float) -> Unit,
    onSetOpacity: (Float) -> Unit,
    onTogglePulse: (Boolean) -> Unit,
    onSaveAsDefault: () -> Unit,
    onClearDefaultLogo: () -> Unit
) {
    val logo = project.logo
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Default Channel Logo / GIF", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Automatically overlays on every news video", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Switch(checked = logo.enabled, onCheckedChange = onToggleLogo)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onPickCustomLogoOrGif,
                colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("pick_custom_logo_button")
            ) {
                Text("Pick PNG / GIF", maxLines = 1)
            }
            OutlinedButton(
                onClick = onResetDefaultLogo,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Use Default Logo", maxLines = 1)
            }
        }

        OutlinedTextField(
            value = logo.channelTag,
            onValueChange = onSetChannelTag,
            label = { Text("Channel Name Tag (Optional, e.g. 24 NEWS)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Corner Position", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LogoPosition.entries) { pos ->
                FilterChip(
                    selected = logo.position == pos,
                    onClick = { onSetPosition(pos) },
                    label = { Text(pos.label) }
                )
            }
        }

        Text("Logo Size: ${(logo.sizePercent * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Slider(
            value = logo.sizePercent,
            onValueChange = onSetSize,
            valueRange = 0.07f..0.26f
        )

        Text("Opacity: ${(logo.opacity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Slider(
            value = logo.opacity,
            onValueChange = onSetOpacity,
            valueRange = 0.3f..1.0f
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Subtle Broadcast Pulse", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Switch(checked = logo.animatedPulse, onCheckedChange = onTogglePulse)
        }

        val hasCustomDefault = !studioSettings.defaultLogoUri.isNullOrBlank() || studioSettings.defaultLogoChannelTag.isNotBlank()
        if (hasCustomDefault) {
            Text(
                text = "Saved default logo & tag auto-apply on new videos",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldReady
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    onSaveAsDefault()
                    savedBanner = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StudioBlack),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_default_logo_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (savedBanner) "Saved Default!" else "Set Default Logo", maxLines = 1)
            }
            if (hasCustomDefault) {
                OutlinedButton(
                    onClick = {
                        onClearDefaultLogo()
                        savedBanner = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NewsCrimson.copy(alpha = 0.6f))
                ) {
                    Text("Clear", color = NewsCrimson, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun FilterToolPanel(
    selectedClip: MediaClip?,
    onSelectFilterForClip: (NewsFilter) -> Unit,
    onUpdateTone: (brightness: Float, contrast: Float) -> Unit,
    onApplyFilterToAll: (NewsFilter) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Broadcast Color Grade", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(NewsFilter.entries) { filter ->
                FilterChip(
                    selected = selectedClip?.filter == filter,
                    onClick = { onSelectFilterForClip(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BroadcastCyan,
                        selectedLabelColor = StudioBlack
                    )
                )
            }
        }
        if (selectedClip != null) {
            Text("Brightness: ${(selectedClip.brightness * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Slider(
                value = selectedClip.brightness,
                onValueChange = { onUpdateTone(it, selectedClip.contrast) },
                valueRange = -0.5f..0.5f
            )
            Text("Contrast: ${(selectedClip.contrast * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Slider(
                value = selectedClip.contrast,
                onValueChange = { onUpdateTone(selectedClip.brightness, it) },
                valueRange = 0.7f..1.4f
            )
            OutlinedButton(
                onClick = { onApplyFilterToAll(selectedClip.filter) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Apply '${selectedClip.filter.label}' to All Clips")
            }
        }
    }
}

@Composable
fun ExportModalDialog(
    exportState: ExportUiState,
    defaultResolution: ExportResolution,
    onStartExport: (ExportResolution) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit,
    onPlayVideo: (android.net.Uri?, java.io.File) -> Unit,
    onShareVideo: (android.net.Uri?, java.io.File) -> Unit
) {
    var chosenResolution by remember(defaultResolution) { mutableStateOf(defaultResolution) }

    AlertDialog(
        onDismissRequest = {
            if (exportState !is ExportUiState.Running) onDismiss()
        },
        containerColor = StudioSurface,
        title = {
            Text(
                text = when (exportState) {
                    is ExportUiState.Idle -> "Fast News MP4 Export"
                    is ExportUiState.Running -> "Rendering News Video..."
                    is ExportUiState.Success -> "Video Saved to Gallery!"
                    is ExportUiState.Error -> "Export Issue"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        },
        text = {
            when (exportState) {
                is ExportUiState.Idle -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Hardware GPU accelerated export. 480p Turbo & 720p HD save ultra-fast on 1GB-2GB RAM phones.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        ExportResolution.entries.forEach { res ->
                            val selected = chosenResolution == res
                            Surface(
                                color = if (selected) NewsCrimson.copy(alpha = 0.16f) else StudioSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) NewsCrimson else StudioOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { chosenResolution = res }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(res.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text("${res.fps} fps • Hardware H.264 + AAC", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (selected) NewsCrimson else StudioBlack)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(res.badge, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
                is ExportUiState.Running -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { exportState.progress.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = NewsCrimson,
                            trackColor = StudioSurfaceElevated
                        )
                        Text(
                            text = exportState.progress.stage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BroadcastCyan
                        )
                    }
                }
                is ExportUiState.Success -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldReady)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Rendered in ${String.format("%.1f", exportState.result.elapsedMs / 1000f)}s",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldReady
                            )
                        }
                        Text(
                            text = "Saved as Movies/NewsCut/${exportState.result.fileName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        OutlinedButton(
                            onClick = { onPlayVideo(exportState.result.galleryUri, exportState.result.cacheFile) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play Exported Video")
                        }
                    }
                }
                is ExportUiState.Error -> {
                    Text(exportState.message, color = NewsCrimson, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            when (exportState) {
                is ExportUiState.Idle -> {
                    Button(
                        onClick = { onStartExport(chosenResolution) },
                        colors = ButtonDefaults.buttonColors(containerColor = NewsCrimson),
                        modifier = Modifier.testTag("confirm_export_button")
                    ) {
                        Text("Render MP4")
                    }
                }
                is ExportUiState.Running -> {
                    TextButton(onClick = onCancelExport) { Text("Cancel", color = NewsCrimson) }
                }
                is ExportUiState.Success -> {
                    Button(
                        onClick = { onShareVideo(exportState.result.galleryUri, exportState.result.cacheFile) },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StudioBlack)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Video")
                    }
                }
                is ExportUiState.Error -> {
                    Button(onClick = onDismiss) { Text("Close") }
                }
            }
        },
        dismissButton = {
            if (exportState is ExportUiState.Idle || exportState is ExportUiState.Success) {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        }
    )
}
