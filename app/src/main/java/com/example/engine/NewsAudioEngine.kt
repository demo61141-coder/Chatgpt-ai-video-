package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.SoundPool
import android.net.Uri
import android.os.Build
import com.example.model.AnimatedStickerItem
import com.example.model.AnimatedStickerKind
import com.example.model.AudioConfig
import com.example.model.AutoSfxKind
import com.example.model.NewsProject
import com.example.model.StickerCategory
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.util.EnumMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

data class BgmPreset(
    val id: String,
    val title: String,
    val subtitle: String
)

object BgmPresetCatalog {
    val presets = listOf(
        BgmPreset("urgent_pulse", "Breaking Pulse", "120 BPM urgent newsroom synth bed"),
        BgmPreset("studio_ambient", "Prime Desk Ambient", "Warm authoritative broadcast pad"),
        BgmPreset("morning_synth", "Morning Brief", "Bright clean editorial chord bed")
    )

    fun getTitle(id: String?): String =
        presets.firstOrNull { it.id == id }?.title ?: "None"
}

/**
 * Generates clean looping 44.1kHz 16-bit mono PCM news beds & broadcast transition SFX.
 */
object ProceduralBgmSynth {
    const val SAMPLE_RATE = 44100
    private const val LOOP_SECONDS = 4
    private const val TOTAL_SAMPLES = SAMPLE_RATE * LOOP_SECONDS

    fun generateLoopPcm(presetId: String): ShortArray {
        val out = ShortArray(TOTAL_SAMPLES)
        when (presetId) {
            "urgent_pulse" -> {
                for (i in 0 until TOTAL_SAMPLES) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val beatPhase = (t * 2.0) % 1.0
                    val pulseEnv = if (beatPhase < 0.18) 1.0 - (beatPhase / 0.18) else 0.15
                    val kick = sin(2.0 * PI * 72.0 * t) * (if (beatPhase < 0.12) (1.0 - beatPhase / 0.12) else 0.0) * 0.42
                    val pad = (
                        sin(2.0 * PI * 220.0 * t) * 0.22 +
                        sin(2.0 * PI * 261.63 * t) * 0.18 +
                        sin(2.0 * PI * 329.63 * t) * 0.16 +
                        sin(2.0 * PI * 440.0 * t) * 0.10 * pulseEnv
                    )
                    val fadeEdge = edgeEnvelope(i, TOTAL_SAMPLES)
                    out[i] = ((kick + pad) * 9500.0 * fadeEdge).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            "morning_synth" -> {
                for (i in 0 until TOTAL_SAMPLES) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val bar = if (t < 2.0) 0 else 1
                    val f1 = if (bar == 0) 261.63 else 196.00
                    val f2 = if (bar == 0) 329.63 else 246.94
                    val f3 = if (bar == 0) 392.00 else 293.66
                    val f4 = if (bar == 0) 493.88 else 329.63
                    val shimmer = 0.7 + 0.3 * sin(2.0 * PI * 1.5 * t)
                    val sample = (
                        sin(2.0 * PI * f1 * t) * 0.26 +
                        sin(2.0 * PI * f2 * t) * 0.22 +
                        sin(2.0 * PI * f3 * t) * 0.20 +
                        sin(2.0 * PI * f4 * t) * 0.14 * shimmer
                    )
                    val fadeEdge = edgeEnvelope(i, TOTAL_SAMPLES)
                    out[i] = (sample * 8500.0 * fadeEdge).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            else -> {
                for (i in 0 until TOTAL_SAMPLES) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val swell = 0.75 + 0.25 * sin(2.0 * PI * 0.5 * t)
                    val sample = (
                        sin(2.0 * PI * 146.83 * t) * 0.32 +
                        sin(2.0 * PI * 220.00 * t) * 0.24 +
                        sin(2.0 * PI * 293.66 * t) * 0.18 * swell +
                        sin(2.0 * PI * 349.23 * t) * 0.12
                    )
                    val fadeEdge = edgeEnvelope(i, TOTAL_SAMPLES)
                    out[i] = (sample * 8800.0 * fadeEdge).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
        }
        return out
    }

    /**
     * Generates a crisp 260ms broadcast news whoosh/chime transition SFX buffer.
     */
    fun generateTransitionSfxPcm(): ShortArray = generateSfxPcm(AutoSfxKind.WHOOSH_SWIPE)

    /**
     * Generates 6 distinct zero-dependency 44.1kHz 16-bit mono PCM motion-graphics SFX buffers.
     */
    fun generateSfxPcm(kind: AutoSfxKind): ShortArray {
        return when (kind) {
            AutoSfxKind.NONE -> ShortArray(0)
            AutoSfxKind.AUTO, AutoSfxKind.POP_BUBBLE -> {
                val len = (SAMPLE_RATE * 0.13).toInt()
                ShortArray(len) { i ->
                    val t = i.toDouble() / len
                    val sec = i.toDouble() / SAMPLE_RATE
                    val freq = 260.0 + 480.0 * t
                    val env = sin(PI * t) * exp(-4.5 * t)
                    (sin(2.0 * PI * freq * sec) * env * 13500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            AutoSfxKind.TECH_CHIME -> {
                val len = (SAMPLE_RATE * 0.24).toInt()
                ShortArray(len) { i ->
                    val t = i.toDouble() / len
                    val sec = i.toDouble() / SAMPLE_RATE
                    val env = minOf(1.0, t * 14.0) * exp(-4.2 * t)
                    val s = sin(2.0 * PI * 880.0 * sec) * 0.55 + sin(2.0 * PI * 1318.51 * sec) * 0.45
                    (s * env * 10500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            AutoSfxKind.ALERT_BUZZ -> {
                val len = (SAMPLE_RATE * 0.22).toInt()
                ShortArray(len) { i ->
                    val t = i.toDouble() / len
                    val sec = i.toDouble() / SAMPLE_RATE
                    val env = minOf(1.0, t * 16.0) * exp(-3.5 * t)
                    val s = sin(2.0 * PI * 310.0 * sec) * 0.55 + sin(2.0 * PI * 155.0 * sec) * 0.45
                    (s * env * 12500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            AutoSfxKind.DATA_TICK -> {
                val len = (SAMPLE_RATE * 0.09).toInt()
                ShortArray(len) { i ->
                    val t = i.toDouble() / len
                    val sec = i.toDouble() / SAMPLE_RATE
                    val env = minOf(1.0, t * 20.0) * exp(-6.5 * t)
                    val s = sin(2.0 * PI * 1420.0 * sec) * 0.65 + sin(2.0 * PI * 2840.0 * sec) * 0.35
                    (s * env * 11500.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            AutoSfxKind.IMPACT_BOOM -> {
                val len = (SAMPLE_RATE * 0.34).toInt()
                var seed = 4099
                ShortArray(len) { i ->
                    val t = i.toDouble() / len
                    val sec = i.toDouble() / SAMPLE_RATE
                    seed = (seed * 1103515245 + 12345) and 0x7fffffff
                    val white = ((seed / 1073741824.0) - 1.0)
                    val freq = 115.0 - 72.0 * t
                    val env = minOf(1.0, t * 24.0) * exp(-3.6 * t)
                    val hit = sin(2.0 * PI * freq * sec) * 0.78 + white * exp(-12.0 * t) * 0.28
                    (hit * env * 16000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            AutoSfxKind.WHOOSH_SWIPE -> {
                val len = (SAMPLE_RATE * 0.26).toInt()
                val out = ShortArray(len)
                var noiseSeed = 1337
                for (i in 0 until len) {
                    val t = i.toDouble() / len
                    noiseSeed = (noiseSeed * 1103515245 + 12345) and 0x7fffffff
                    val white = ((noiseSeed / 1073741824.0) - 1.0)
                    val env = sin(PI * t) * exp(-2.8 * t)
                    val tone = sin(2.0 * PI * (680.0 - 380.0 * t) * (i.toDouble() / SAMPLE_RATE)) * 0.35
                    val swoosh = white * 0.28 + tone
                    out[i] = (swoosh * env * 11000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                out
            }
        }
    }

    private fun edgeEnvelope(idx: Int, total: Int): Double {
        val ramp = 400
        return when {
            idx < ramp -> idx.toDouble() / ramp
            idx > total - ramp -> (total - idx).toDouble() / ramp
            else -> 1.0
        }
    }
}

class VoiceoverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(): File? {
        stopRecording()
        val dir = File(context.filesDir, "voiceovers").apply { mkdirs() }
        val file = File(dir, "vo_${System.currentTimeMillis()}.m4a")
        return try {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            currentFile = file
            file
        } catch (_: Throwable) {
            runCatching { file.delete() }
            null
        }
    }

    fun stopRecording(): File? {
        val r = recorder ?: return null
        val file = currentFile
        recorder = null
        currentFile = null
        return try {
            r.stop()
            r.release()
            file
        } catch (_: Throwable) {
            runCatching { r.release() }
            null
        }
    }
}

class PreviewAudioController(private val context: Context) {
    private var voicePlayer: MediaPlayer? = null
    private var bgmPlayer: MediaPlayer? = null
    private var synthTrack: AudioTrack? = null
    private var loadedVoiceUri: String? = null
    private var loadedBgmUri: String? = null
    private var loadedPresetId: String? = null
    private var cachedVoiceDurMs: Int = 1
    private var cachedBgmDurMs: Int = 1
    private var lastSyncCheckWallMs: Long = 0L
    private var lastAppliedVoiceVol: Float = -1f
    private var lastAppliedBgmVol: Float = -1f

    private var soundPool: SoundPool? = null
    private val sfxLoadedIds = EnumMap<AutoSfxKind, Int>(AutoSfxKind::class.java)
    private val sfxInitStarted = AtomicBoolean(false)
    @Volatile
    private var sfxReady = false
    private var lastSfxPlayheadMs: Long = -1L

    private fun ensureSfxPoolLoaded() {
        if (!sfxInitStarted.compareAndSet(false, true)) return
        Thread {
            runCatching {
                val pool = SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build()
                soundPool = pool
                val dir = File(context.cacheDir, "sfx_cache").apply { mkdirs() }
                val kinds = listOf(
                    AutoSfxKind.WHOOSH_SWIPE,
                    AutoSfxKind.POP_BUBBLE,
                    AutoSfxKind.TECH_CHIME,
                    AutoSfxKind.ALERT_BUZZ,
                    AutoSfxKind.DATA_TICK,
                    AutoSfxKind.IMPACT_BOOM
                )
                for (k in kinds) {
                    val wavFile = File(dir, "sfx_${k.name.lowercase()}.wav")
                    if (!wavFile.exists() || wavFile.length() < 100L) {
                        writeMonoWav(wavFile, ProceduralBgmSynth.generateSfxPcm(k))
                    }
                    val id = pool.load(wavFile.absolutePath, 1)
                    sfxLoadedIds[k] = id
                }
                sfxReady = true
            }
        }.start()
    }

    private fun writeMonoWav(file: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        DataOutputStream(BufferedOutputStream(FileOutputStream(file))).use { dos ->
            dos.writeBytes("RIFF")
            dos.writeInt(Integer.reverseBytes(36 + dataBytes))
            dos.writeBytes("WAVEfmt ")
            dos.writeInt(Integer.reverseBytes(16))
            dos.writeShort(java.lang.Short.reverseBytes(1.toShort()).toInt())
            dos.writeShort(java.lang.Short.reverseBytes(1.toShort()).toInt())
            dos.writeInt(Integer.reverseBytes(ProceduralBgmSynth.SAMPLE_RATE))
            dos.writeInt(Integer.reverseBytes(ProceduralBgmSynth.SAMPLE_RATE * 2))
            dos.writeShort(java.lang.Short.reverseBytes(2.toShort()).toInt())
            dos.writeShort(java.lang.Short.reverseBytes(16.toShort()).toInt())
            dos.writeBytes("data")
            dos.writeInt(Integer.reverseBytes(dataBytes))
            for (s in pcm) {
                dos.writeShort(java.lang.Short.reverseBytes(s).toInt())
            }
        }
    }

    fun syncAndPlay(project: NewsProject, positionMs: Long, forceSync: Boolean = false) {
        syncAndPlay(project.audio, positionMs, forceSync)
        if (!project.audio.sfxOnTransitions) {
            lastSfxPlayheadMs = positionMs
            return
        }
        ensureSfxPoolLoaded()
        if (!sfxReady) {
            lastSfxPlayheadMs = positionMs
            return
        }

        val prev = lastSfxPlayheadMs
        lastSfxPlayheadMs = positionMs
        if (forceSync) return

        // Handle start-from-zero beat or normal monotonic forward advance
        val windowStart = if (prev < 0L && positionMs <= 300L) 0L else if (prev >= 0L && positionMs > prev && (positionMs - prev) <= 450L) prev + 1L else return

        var playedContextual = false
        for (st in project.animatedStickers) {
            if (st.startMs in windowStart..positionMs) {
                val resolved = AudioMixEncoder.resolveEffectiveSfxKind(st)
                if (resolved != AutoSfxKind.NONE) {
                    playSfx(resolved, 0.58f)
                    playedContextual = true
                    break
                }
            }
        }
        if (!playedContextual && project.clips.size > 1) {
            var cursorMs = 0L
            for (i in 0 until project.clips.lastIndex) {
                val c = project.clips[i]
                cursorMs += (c.durationMs / c.speed.coerceAtLeast(0.25f)).toLong().coerceAtLeast(800L)
                if (cursorMs in windowStart..positionMs) {
                    playSfx(AutoSfxKind.WHOOSH_SWIPE, 0.42f)
                    break
                }
            }
        }
    }

    private fun playSfx(kind: AutoSfxKind, gain: Float) {
        val pool = soundPool ?: return
        val id = sfxLoadedIds[kind] ?: return
        pool.play(id, gain, gain, 1, 0, 1.0f)
    }

    fun syncAndPlay(config: AudioConfig, positionMs: Long, forceSync: Boolean = false) {
        val nowWall = System.currentTimeMillis()
        val shouldCheckPosition = forceSync || (nowWall - lastSyncCheckWallMs) >= 250L
        if (shouldCheckPosition) {
            lastSyncCheckWallMs = nowWall
        }

        val effectiveBgmVol = if (config.autoDucking && !config.voiceoverUri.isNullOrBlank()) {
            (config.bgmVolume * 0.35f).coerceIn(0f, 1f)
        } else {
            config.bgmVolume.coerceIn(0f, 1f)
        }

        if (!config.voiceoverUri.isNullOrBlank()) {
            val newlyCreated = loadedVoiceUri != config.voiceoverUri || voicePlayer == null
            if (newlyCreated) {
                releaseVoice()
                voicePlayer = createMediaPlayer(config.voiceoverUri)
                cachedVoiceDurMs = voicePlayer?.duration?.coerceAtLeast(1) ?: 1
                loadedVoiceUri = config.voiceoverUri
                lastAppliedVoiceVol = -1f
            }
            voicePlayer?.let { vp ->
                val v = config.voiceoverVolume.coerceIn(0f, 1f)
                if (kotlin.math.abs(v - lastAppliedVoiceVol) > 0.01f) {
                    vp.setVolume(v, v)
                    lastAppliedVoiceVol = v
                }
                if (newlyCreated || shouldCheckPosition) {
                    if (positionMs < cachedVoiceDurMs) {
                        if (abs(vp.currentPosition - positionMs) > 350) {
                            vp.seekTo(positionMs.toInt())
                        }
                        if (!vp.isPlaying) vp.start()
                    } else if (vp.isPlaying) {
                        vp.pause()
                    }
                }
            }
        } else {
            releaseVoice()
        }

        if (!config.bgmUri.isNullOrBlank()) {
            stopSynthTrack()
            val newlyCreated = loadedBgmUri != config.bgmUri || bgmPlayer == null
            if (newlyCreated) {
                releaseBgm()
                bgmPlayer = createMediaPlayer(config.bgmUri)?.apply { isLooping = true }
                cachedBgmDurMs = bgmPlayer?.duration?.coerceAtLeast(1) ?: 1
                loadedBgmUri = config.bgmUri
                lastAppliedBgmVol = -1f
            }
            bgmPlayer?.let { bp ->
                if (kotlin.math.abs(effectiveBgmVol - lastAppliedBgmVol) > 0.01f) {
                    bp.setVolume(effectiveBgmVol, effectiveBgmVol)
                    lastAppliedBgmVol = effectiveBgmVol
                }
                if (newlyCreated || shouldCheckPosition) {
                    val target = (positionMs % cachedBgmDurMs).toInt()
                    if (abs(bp.currentPosition - target) > 450) {
                        bp.seekTo(target)
                    }
                    if (!bp.isPlaying) bp.start()
                }
            }
        } else if (!config.bgmPresetId.isNullOrBlank()) {
            releaseBgm()
            if (loadedPresetId != config.bgmPresetId || synthTrack == null) {
                stopSynthTrack()
                startSynthTrack(config.bgmPresetId, effectiveBgmVol)
                loadedPresetId = config.bgmPresetId
                lastAppliedBgmVol = effectiveBgmVol
            } else {
                if (kotlin.math.abs(effectiveBgmVol - lastAppliedBgmVol) > 0.01f) {
                    synthTrack?.setVolume(effectiveBgmVol)
                    lastAppliedBgmVol = effectiveBgmVol
                }
                if (shouldCheckPosition && synthTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    synthTrack?.play()
                }
            }
        } else {
            releaseBgm()
            stopSynthTrack()
        }
    }

    fun pause() {
        lastSyncCheckWallMs = 0L
        lastSfxPlayheadMs = -1L
        runCatching { if (voicePlayer?.isPlaying == true) voicePlayer?.pause() }
        runCatching { if (bgmPlayer?.isPlaying == true) bgmPlayer?.pause() }
        runCatching { if (synthTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) synthTrack?.pause() }
    }

    fun release() {
        releaseVoice()
        releaseBgm()
        stopSynthTrack()
        runCatching { soundPool?.release() }
        soundPool = null
        sfxLoadedIds.clear()
        sfxReady = false
    }

    private fun createMediaPlayer(uriStr: String): MediaPlayer? {
        return runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, Uri.parse(uriStr))
                prepare()
            }
        }.getOrNull()
    }

    private fun startSynthTrack(presetId: String, volume: Float) {
        runCatching {
            val pcm = ProceduralBgmSynth.generateLoopPcm(presetId)
            val byteLen = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(ProceduralBgmSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteLen)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.setLoopPoints(0, pcm.size, -1)
            track.setVolume(volume)
            track.play()
            synthTrack = track
        }
    }

    private fun releaseVoice() {
        runCatching { voicePlayer?.release() }
        voicePlayer = null
        loadedVoiceUri = null
    }

    private fun releaseBgm() {
        runCatching { bgmPlayer?.release() }
        bgmPlayer = null
        loadedBgmUri = null
    }

    private fun stopSynthTrack() {
        runCatching { synthTrack?.stop(); synthTrack?.release() }
        synthTrack = null
        loadedPresetId = null
    }
}

object AudioMixEncoder {

    private const val TARGET_SAMPLE_RATE = 44100
    private const val TARGET_CHANNELS = 1
    private const val AAC_BITRATE = 128_000

    data class SfxEvent(
        val sampleIndex: Long,
        val kind: AutoSfxKind,
        val gain: Float
    )

    fun hasAnyAudio(project: NewsProject): Boolean {
        val cfg = project.audio
        return !cfg.voiceoverUri.isNullOrBlank() ||
            !cfg.bgmUri.isNullOrBlank() ||
            !cfg.bgmPresetId.isNullOrBlank() ||
            (cfg.sfxOnTransitions && (project.clips.size > 1 || project.animatedStickers.any { it.sfxKind != AutoSfxKind.NONE }))
    }

    fun computeTransitionSampleIndices(project: NewsProject): List<Long> {
        if (!project.audio.sfxOnTransitions || project.clips.size <= 1) return emptyList()
        val points = mutableListOf<Long>()
        var cursorMs = 0L
        for (i in 0 until project.clips.lastIndex) {
            val c = project.clips[i]
            val dur = (c.durationMs / c.speed.coerceAtLeast(0.25f)).toLong().coerceAtLeast(800L)
            cursorMs += dur
            points += (cursorMs * TARGET_SAMPLE_RATE) / 1000L
        }
        return points
    }

    fun resolveEffectiveSfxKind(sticker: AnimatedStickerItem, isFirstBeat: Boolean = false): AutoSfxKind {
        if (sticker.sfxKind != AutoSfxKind.AUTO) return sticker.sfxKind
        if (sticker.isNegated || sticker.kind == AnimatedStickerKind.STAMP_REJECT_X ||
            sticker.kind == AnimatedStickerKind.PROS_COMPARISON_ROW
        ) {
            return AutoSfxKind.ALERT_BUZZ
        }
        if (isFirstBeat && (sticker.kind.category == StickerCategory.WAR_FIGHT ||
                sticker.kind.category == StickerCategory.MILITARY_BORDER ||
                sticker.kind.category == StickerCategory.FORCES_DEFENSE)
        ) {
            return AutoSfxKind.IMPACT_BOOM
        }
        return when (sticker.kind) {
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

    fun computeContextualSfxEvents(project: NewsProject): List<SfxEvent> {
        if (!project.audio.sfxOnTransitions) return emptyList()
        val events = mutableListOf<SfxEvent>()

        val stickerSampleWindows = mutableListOf<Long>()
        project.animatedStickers.forEachIndexed { idx, st ->
            val kind = resolveEffectiveSfxKind(st, isFirstBeat = idx == 0)
            if (kind != AutoSfxKind.NONE) {
                val sampleIdx = (st.startMs.coerceAtLeast(0L) * TARGET_SAMPLE_RATE) / 1000L
                events.add(SfxEvent(sampleIdx, kind, 0.62f))
                stickerSampleWindows.add(sampleIdx)
            }
        }

        val cutOffsets = computeTransitionSampleIndices(project)
        val overlapSamples = (120L * TARGET_SAMPLE_RATE) / 1000L
        for (cutSample in cutOffsets) {
            val hasNearbySticker = stickerSampleWindows.any { kotlin.math.abs(it - cutSample) <= overlapSamples }
            events.add(
                SfxEvent(
                    sampleIndex = cutSample,
                    kind = AutoSfxKind.WHOOSH_SWIPE,
                    gain = if (hasNearbySticker) 0.28f else 0.50f
                )
            )
        }
        return events.sortedBy { it.sampleIndex }
    }

    fun exportMixedAudioMp4(
        context: Context,
        project: NewsProject,
        durationMs: Long,
        outputAudioMp4: File,
        workDir: File
    ): Boolean {
        val config = project.audio
        if (!hasAnyAudio(project) || durationMs <= 0L) return false

        val voPcmFile = File(workDir, "vo_mix.pcm")
        val bgmPcmFile = File(workDir, "bgm_mix.pcm")

        return try {
            val hasVo = !config.voiceoverUri.isNullOrBlank() &&
                decodeAudioUriToMono44kPcm(context, Uri.parse(config.voiceoverUri), voPcmFile, durationMs)

            val hasBgmFile = !config.bgmUri.isNullOrBlank() &&
                decodeAudioUriToMono44kPcm(context, Uri.parse(config.bgmUri), bgmPcmFile, durationMs)

            val synthBgm = if (!hasBgmFile && !config.bgmPresetId.isNullOrBlank()) {
                ProceduralBgmSynth.generateLoopPcm(config.bgmPresetId)
            } else {
                null
            }

            val sfxEvents = computeContextualSfxEvents(project)
            val sfxBuffers = EnumMap<AutoSfxKind, ShortArray>(AutoSfxKind::class.java)
            for (ev in sfxEvents) {
                if (ev.kind !in sfxBuffers && ev.kind != AutoSfxKind.NONE) {
                    sfxBuffers[ev.kind] = ProceduralBgmSynth.generateSfxPcm(ev.kind)
                }
            }

            if (!hasVo && !hasBgmFile && synthBgm == null && sfxEvents.isEmpty()) {
                return false
            }

            mixAndEncodeAac(
                voPcmFile = if (hasVo) voPcmFile else null,
                bgmPcmFile = if (hasBgmFile) bgmPcmFile else null,
                synthBgm = synthBgm,
                sfxEvents = sfxEvents,
                sfxBuffers = sfxBuffers,
                config = config,
                durationMs = durationMs,
                outputAudioMp4 = outputAudioMp4
            )
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { voPcmFile.delete() }
            runCatching { bgmPcmFile.delete() }
        }
    }

    private fun decodeAudioUriToMono44kPcm(
        context: Context,
        uri: Uri,
        outPcmFile: File,
        maxDurationMs: Long
    ): Boolean {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return false

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return false
            val srcRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val srcChannels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val outStream = DataOutputStream(BufferedOutputStream(FileOutputStream(outPcmFile), 16384))
            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            var writtenSamples = 0L
            val maxSamples = (maxDurationMs * TARGET_SAMPLE_RATE) / 1000L
            var phaseAccumulator = 0.0
            val rateStep = srcRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()

            outStream.use { dos ->
                while (!sawOutputEos && writtenSamples < maxSamples) {
                    if (!sawInputEos) {
                        val inIdx = decoder.dequeueInputBuffer(5000)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = decoder.dequeueOutputBuffer(info, 5000)
                    if (outIdx >= 0) {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val frameCount = shortBuf.remaining() / srcChannels
                            val monoSrc = ShortArray(frameCount)
                            for (f in 0 until frameCount) {
                                var sum = 0
                                for (c in 0 until srcChannels) {
                                    sum += shortBuf.get().toInt()
                                }
                                monoSrc[f] = (sum / srcChannels).toShort()
                            }

                            while (phaseAccumulator < frameCount && writtenSamples < maxSamples) {
                                val idx0 = phaseAccumulator.toInt()
                                val sample = monoSrc[idx0]
                                dos.writeShort(java.lang.Short.reverseBytes(sample).toInt())
                                writtenSamples++
                                phaseAccumulator += rateStep
                            }
                            phaseAccumulator -= frameCount
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            }
            writtenSamples > 0
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { decoder?.stop(); decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun mixAndEncodeAac(
        voPcmFile: File?,
        bgmPcmFile: File?,
        synthBgm: ShortArray?,
        sfxEvents: List<SfxEvent>,
        sfxBuffers: Map<AutoSfxKind, ShortArray>,
        config: AudioConfig,
        durationMs: Long,
        outputAudioMp4: File
    ): Boolean {
        val totalSamples = (durationMs * TARGET_SAMPLE_RATE) / 1000L
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            TARGET_SAMPLE_RATE,
            TARGET_CHANNELS
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val muxer = MediaMuxer(outputAudioMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrack = -1
        var muxerStarted = false

        val voStream = voPcmFile?.let { BufferedInputStream(FileInputStream(it), 32768) }
        var bgmStream = bgmPcmFile?.let { BufferedInputStream(FileInputStream(it), 32768) }
        val voChunkBytes = ByteArray(2048)
        val bgmChunkBytes = ByteArray(2048)
        val outChunkBytes = ByteArray(2048)

        try {
            val chunkSamples = 1024
            var sampleCursor = 0L
            var synthCursor = 0
            var duckEnvelope = 1.0f
            var nextEventIdx = 0
            val activeEvents = ArrayList<SfxEvent>(6)
            val bufInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        if (sampleCursor >= totalSamples) {
                            encoder.queueInputBuffer(
                                inIdx, 0, 0,
                                (sampleCursor * 1_000_000L) / TARGET_SAMPLE_RATE,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val count = minOf(chunkSamples.toLong(), totalSamples - sampleCursor).toInt()
                            val byteLen = count * 2

                            val voRead = if (voStream != null) readFullyOrZero(voStream, voChunkBytes, byteLen) else 0
                            if (bgmStream != null && bgmPcmFile != null) {
                                fillLoopingBgmBytes(bgmStream, bgmPcmFile, bgmChunkBytes, byteLen)?.let { reopened ->
                                    bgmStream = reopened
                                }
                            }

                            val chunkEndSample = sampleCursor + count
                            while (nextEventIdx < sfxEvents.size && sfxEvents[nextEventIdx].sampleIndex < chunkEndSample) {
                                activeEvents.add(sfxEvents[nextEventIdx])
                                nextEventIdx++
                            }
                            activeEvents.removeAll { ev ->
                                val len = sfxBuffers[ev.kind]?.size ?: 0
                                sampleCursor >= ev.sampleIndex + len
                            }

                            for (i in 0 until count) {
                                val currentGlobalSample = sampleCursor + i
                                val bOff = i * 2
                                val voRaw: Int = if (voStream != null && bOff + 1 < voRead) {
                                    ((voChunkBytes[bOff + 1].toInt() shl 8) or (voChunkBytes[bOff].toInt() and 0xFF)).toShort().toInt()
                                } else {
                                    0
                                }

                                val voShaped = if (config.voiceBoost && voRaw != 0) {
                                    (tanh(voRaw / 22000.0 * 1.45) * 28000.0).toInt()
                                } else {
                                    voRaw
                                }

                                val bgmRaw: Int = when {
                                    bgmStream != null -> {
                                        ((bgmChunkBytes[bOff + 1].toInt() shl 8) or (bgmChunkBytes[bOff].toInt() and 0xFF)).toShort().toInt()
                                    }
                                    synthBgm != null -> {
                                        val v = synthBgm[synthCursor % synthBgm.size].toInt()
                                        synthCursor++
                                        v
                                    }
                                    else -> 0
                                }

                                var sfxSample = 0f
                                for (aIdx in 0 until activeEvents.size) {
                                    val ev = activeEvents[aIdx]
                                    val buf = sfxBuffers[ev.kind] ?: continue
                                    val delta = (currentGlobalSample - ev.sampleIndex).toInt()
                                    if (delta in buf.indices) {
                                        sfxSample += buf[delta].toFloat() * ev.gain
                                    }
                                }

                                val targetDuck = if (config.autoDucking && voStream != null && abs(voRaw) > 380) {
                                    0.32f
                                } else {
                                    1.0f
                                }
                                duckEnvelope += (targetDuck - duckEnvelope) * 0.015f

                                val mixed = (voShaped * config.voiceoverVolume + bgmRaw * config.bgmVolume * duckEnvelope + sfxSample)
                                    .toInt()
                                    .coerceIn(-32767, 32767)
                                outChunkBytes[bOff] = (mixed and 0xFF).toByte()
                                outChunkBytes[bOff + 1] = ((mixed shr 8) and 0xFF).toByte()
                            }

                            inBuf.put(outChunkBytes, 0, byteLen)
                            val ptsUs = (sampleCursor * 1_000_000L) / TARGET_SAMPLE_RATE
                            encoder.queueInputBuffer(inIdx, 0, byteLen, ptsUs, 0)
                            sampleCursor += count
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(bufInfo, 5000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        muxerTrack = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if ((bufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufInfo.size = 0
                        }
                        if (bufInfo.size > 0 && muxerStarted && outBuf != null) {
                            outBuf.position(bufInfo.offset)
                            outBuf.limit(bufInfo.offset + bufInfo.size)
                            muxer.writeSampleData(muxerTrack, outBuf, bufInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            return true
        } finally {
            runCatching { voStream?.close() }
            runCatching { bgmStream?.close() }
            runCatching { encoder.stop(); encoder.release() }
            runCatching { if (muxerStarted) muxer.stop(); muxer.release() }
        }
    }

    private fun readFullyOrZero(stream: BufferedInputStream, dest: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val r = stream.read(dest, total, length - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private fun fillLoopingBgmBytes(
        stream: BufferedInputStream,
        bgmPcmFile: File,
        dest: ByteArray,
        length: Int
    ): BufferedInputStream? {
        var total = 0
        var active = stream
        var loopedThisChunk = false
        while (total < length) {
            val r = active.read(dest, total, length - total)
            if (r <= 0) {
                if (!loopedThisChunk && bgmPcmFile.length() > 0L) {
                    loopedThisChunk = true
                    runCatching { active.close() }
                    active = BufferedInputStream(FileInputStream(bgmPcmFile), 32768)
                    continue
                }
                dest.fill(0, total, length)
                break
            }
            total += r
        }
        return if (active !== stream) active else null
    }
}
