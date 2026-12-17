package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.AnimatedStickerItem
import com.example.model.ClipType
import com.example.model.FitMode
import com.example.model.LowerThirdStyle
import com.example.model.MediaClip
import com.example.model.MotionCardStyle
import com.example.model.NewsFilter
import com.example.model.NewsProject
import com.example.model.NewsTransition
import com.example.model.OverlayStyle
import com.example.model.PhotoMotionPreset
import com.example.model.SubtitleAnimation
import com.example.model.SubtitleFontOption
import com.example.model.SubtitleLineMode
import com.example.model.SubtitlePresetStyle
import com.example.model.SubtitleStyleConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Unified WYSIWYG broadcast frame renderer with Smart Auto-Fit (never crops subjects on 9:16),
 * cached layouts/shaders for ultra-fast rendering, and English + Bengali typography.
 */
class NewsFrameRenderer(
    context: Context,
    private val bitmapLoader: BitmapLoader
) {
    private val headlineTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.barlow_condensed) ?: Typeface.DEFAULT_BOLD
    private val bodyTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
    private val monoTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
    private val bengaliTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.SANS_SERIF

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val backdropPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val matrix = Matrix()
    private val rectF = RectF()
    private val clipPath = Path()

    // Per-renderer caches to avoid allocations across 500+ export frames
    private var cachedVignetteKey: Long = -1L
    private var cachedVignetteShader: LinearGradient? = null

    private var cachedEmptyKey: Long = -1L
    private var cachedEmptyShader: LinearGradient? = null

    private var cachedHeadlineKey: String = ""
    private var cachedHeadlineLayout: StaticLayout? = null

    private var cachedSubKey: String = ""
    private var cachedSubLines: List<List<Pair<String, Int>>> = emptyList()

    private val filterCache = HashMap<String, ColorMatrixColorFilter?>(12)

    companion object {
        private val WHITESPACE_REGEX = Regex("""\s+""")
    }

    private fun resolveTypeface(text: String, preferred: Typeface): Typeface {
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        return if (hasBengali) bengaliTypeface else preferred
    }

    private fun getColorFilter(clip: MediaClip): ColorMatrixColorFilter? {
        val hasCustomTone = abs(clip.brightness) > 0.01f || abs(clip.contrast - 1f) > 0.01f
        if (clip.filter == NewsFilter.NONE && !hasCustomTone) return null

        val key = "${clip.filter.ordinal}_${(clip.brightness * 100).toInt()}_${(clip.contrast * 100).toInt()}"
        filterCache[key]?.let { return it }

        val cm = ColorMatrix()
        when (clip.filter) {
            NewsFilter.NONE -> Unit
            NewsFilter.BROADCAST_CRISP -> cm.setSaturation(1.16f)
            NewsFilter.CINEMA_DRAMA -> cm.set(floatArrayOf(
                1.15f, 0f, 0f, 0f, -15f,
                0f, 1.08f, 0f, 0f, -10f,
                0f, 0f, 1.02f, 0f, -5f,
                0f, 0f, 0f, 1f, 0f
            ))
            NewsFilter.COOL_TECH -> cm.set(floatArrayOf(
                0.92f, 0f, 0f, 0f, 0f,
                0f, 1.02f, 0f, 0f, 4f,
                0f, 0f, 1.18f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            ))
            NewsFilter.WARM_ARCHIVE -> cm.set(floatArrayOf(
                1.15f, 0.08f, 0f, 0f, 8f,
                0.05f, 1.05f, 0f, 0f, 4f,
                0f, 0f, 0.84f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
            NewsFilter.NOIR_DOC -> cm.setSaturation(0.15f)
        }

        if (hasCustomTone) {
            val c = clip.contrast.coerceIn(0.6f, 1.5f)
            val b = (clip.brightness * 90f).coerceIn(-80f, 80f)
            val translate = (-0.5f * c + 0.5f) * 255f + b
            val tone = ColorMatrix(floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            ))
            cm.postConcat(tone)
        }
        return ColorMatrixColorFilter(cm).also { filterCache[key] = it }
    }

    fun renderFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: NewsProject,
        positionMs: Long,
        targetBitmapDim: Int = 720
    ) {
        canvas.drawColor(Color.rgb(9, 12, 18))

        val clips = project.clips
        if (clips.isEmpty()) {
            drawEmptyStage(canvas, width, height, project)
            drawBroadcastChrome(canvas, width, height, project, positionMs, targetBitmapDim, -1, 0f)
            return
        }

        var cursorMs = 0L
        var activeIdx = clips.lastIndex
        var clipLocalMs = 0L
        var clipEffectiveDurMs = 4000L

        for (i in clips.indices) {
            val dur = effectiveDurationMs(clips[i])
            if (positionMs < cursorMs + dur || i == clips.lastIndex) {
                activeIdx = i
                clipLocalMs = (positionMs - cursorMs).coerceIn(0L, dur)
                clipEffectiveDurMs = dur
                break
            }
            cursorMs += dur
        }

        val currentClip = clips[activeIdx]
        val currentProgress = (clipLocalMs.toFloat() / clipEffectiveDurMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

        val transition = currentClip.transitionOut
        val transDur = transition.durationMs.coerceAtMost(clipEffectiveDurMs / 2L)
        val hasNext = activeIdx < clips.lastIndex
        val inTransition = hasNext && transDur > 0L && clipLocalMs >= (clipEffectiveDurMs - transDur)

        if (!inTransition) {
            drawClipFrame(
                canvas = canvas,
                width = width,
                height = height,
                clip = currentClip,
                progress = currentProgress,
                localMs = clipLocalMs,
                targetDim = targetBitmapDim,
                alpha = 255
            )
        } else {
            val t = ((clipLocalMs - (clipEffectiveDurMs - transDur)).toFloat() / transDur.toFloat()).coerceIn(0f, 1f)
            val nextClip = clips[activeIdx + 1]
            renderTransitionPair(
                canvas = canvas,
                width = width,
                height = height,
                outgoing = currentClip,
                outProgress = currentProgress,
                outLocalMs = clipLocalMs,
                incoming = nextClip,
                transition = transition,
                t = t,
                primaryColor = project.primaryColorHex.toInt(),
                targetDim = targetBitmapDim
            )
        }

        drawBroadcastVignette(canvas, width, height)
        drawBroadcastChrome(canvas, width, height, project, positionMs, targetBitmapDim, activeIdx, currentProgress)
    }

    private fun effectiveDurationMs(clip: MediaClip): Long =
        (clip.durationMs / clip.speed.coerceAtLeast(0.25f)).toLong().coerceAtLeast(800L)

    private fun drawEmptyStage(canvas: Canvas, w: Int, h: Int, project: NewsProject) {
        val emptyKey = (w.toLong() shl 32) xor h.toLong()
        val emptyShader = if (cachedEmptyKey == emptyKey && cachedEmptyShader != null) {
            cachedEmptyShader
        } else {
            LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.rgb(15, 22, 36),
                Color.rgb(9, 12, 18),
                Shader.TileMode.CLAMP
            ).also {
                cachedEmptyKey = emptyKey
                cachedEmptyShader = it
            }
        }
        solidPaint.shader = emptyShader
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), solidPaint)
        solidPaint.shader = null

        textPaint.typeface = headlineTypeface
        textPaint.color = Color.argb(180, 226, 232, 240)
        textPaint.textSize = w * 0.045f
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("ADD PHOTOS OR VIDEO CLIPS TO BEGIN", w / 2f, h * 0.44f, textPaint)

        textPaint.typeface = bodyTypeface
        textPaint.color = Color.argb(130, 148, 163, 184)
        textPaint.textSize = w * 0.025f
        canvas.drawText(
            "Auto-animations & ${project.liveBadgeLabel} graphics ready",
            w / 2f,
            h * 0.51f,
            textPaint
        )
    }

    private fun renderTransitionPair(
        canvas: Canvas,
        width: Int,
        height: Int,
        outgoing: MediaClip,
        outProgress: Float,
        outLocalMs: Long,
        incoming: MediaClip,
        transition: NewsTransition,
        t: Float,
        primaryColor: Int,
        targetDim: Int
    ) {
        val eased = easeInOut(t)
        when (transition) {
            NewsTransition.CROSSFADE -> {
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, (eased * 255).toInt())
            }
            NewsTransition.FLASH_WHITE -> {
                if (t < 0.5f) {
                    drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                    val flashAlpha = ((t / 0.5f) * 235).toInt()
                    solidPaint.color = Color.argb(flashAlpha, 255, 255, 255)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), solidPaint)
                } else {
                    drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, 255)
                    val flashAlpha = (((1f - t) / 0.5f) * 235).toInt()
                    solidPaint.color = Color.argb(flashAlpha, 255, 255, 255)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), solidPaint)
                }
            }
            NewsTransition.SLIDE_LEFT -> {
                canvas.save()
                canvas.translate(-width * eased, 0f)
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                canvas.restore()

                canvas.save()
                canvas.translate(width * (1f - eased), 0f)
                drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, 255)
                canvas.restore()
            }
            NewsTransition.SLIDE_RIGHT -> {
                canvas.save()
                canvas.translate(width * eased, 0f)
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                canvas.restore()

                canvas.save()
                canvas.translate(-width * (1f - eased), 0f)
                drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, 255)
                canvas.restore()
            }
            NewsTransition.WIPE_BAR -> {
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                val wipeX = width * eased
                canvas.save()
                canvas.clipRect(0f, 0f, wipeX, height.toFloat())
                drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, 255)
                canvas.restore()
                solidPaint.color = primaryColor
                val barW = width * 0.025f
                canvas.drawRect(wipeX - barW / 2f, 0f, wipeX + barW / 2f, height.toFloat(), solidPaint)
            }
            NewsTransition.ZOOM_CUT -> {
                if (t < 0.5f) {
                    val zoom = 1f + (t / 0.5f) * 0.25f
                    canvas.save()
                    canvas.scale(zoom, zoom, width / 2f, height / 2f)
                    drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                    canvas.restore()
                } else {
                    val zoom = 1.2f - ((t - 0.5f) / 0.5f) * 0.2f
                    canvas.save()
                    canvas.scale(zoom, zoom, width / 2f, height / 2f)
                    drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, 255)
                    canvas.restore()
                }
            }
            NewsTransition.SHUTTER_BLIND -> {
                drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, 255)
                val split = (height / 2f) * eased
                canvas.save()
                canvas.clipRect(0f, 0f, width.toFloat(), (height / 2f) - split)
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                canvas.restore()
                canvas.save()
                canvas.clipRect(0f, (height / 2f) + split, width.toFloat(), height.toFloat())
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
                canvas.restore()
            }
            NewsTransition.GLITCH_SCAN -> {
                val baseClip = if (t < 0.5f) outgoing else incoming
                val baseProg = if (t < 0.5f) outProgress else 0f
                val baseMs = if (t < 0.5f) outLocalMs else 0L
                drawClipFrame(canvas, width, height, baseClip, baseProg, baseMs, targetDim, 255)
                for (b in 0 until 5) {
                    val y = height * ((b * 0.19f + t * 0.7f) % 1f)
                    solidPaint.color = if (b % 2 == 0) Color.argb(130, 6, 182, 212) else Color.argb(130, 225, 29, 72)
                    canvas.drawRect(0f, y, width.toFloat(), y + height * 0.025f, solidPaint)
                }
            }
            NewsTransition.DIP_BLACK -> {
                if (t < 0.5f) {
                    val alpha = ((1f - (t / 0.5f)) * 255).toInt()
                    drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, alpha)
                } else {
                    val alpha = (((t - 0.5f) / 0.5f) * 255).toInt()
                    drawClipFrame(canvas, width, height, incoming, 0f, 0L, targetDim, alpha)
                }
            }
            NewsTransition.HARD_CUT -> {
                drawClipFrame(canvas, width, height, outgoing, outProgress, outLocalMs, targetDim, 255)
            }
        }
    }

    private fun drawClipFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        clip: MediaClip,
        progress: Float,
        localMs: Long,
        targetDim: Int,
        alpha: Int
    ) {
        if (clip.type == ClipType.ANIMATED_SCENE) {
            AnimatedStickerCanvasRenderer.drawAnimatedSceneBackdrop(
                canvas = canvas,
                w = width,
                h = height,
                categoryName = clip.sceneThemeId,
                progress = progress,
                localMs = localMs,
                alpha = alpha
            )
            return
        }

        val sampleTime = if (clip.type == ClipType.VIDEO) {
            clip.trimStartMs + (localMs * clip.speed).toLong()
        } else {
            0L
        }
        val bmp = bitmapLoader.loadBitmap(clip.uri, targetDim, sampleTime) ?: return

        val scaleX = width.toFloat() / bmp.width.toFloat()
        val scaleY = height.toFloat() / bmp.height.toFloat()
        val bmpRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
        val canvasRatio = width.toFloat() / height.coerceAtLeast(1)

        // Smart Auto-Fit: if orientation/aspect ratio differs (e.g. wide photo in 9:16), never crop people/scene!
        val useBlurBackdrop = clip.fitMode == FitMode.BLUR_FIT ||
            (clip.fitMode == FitMode.AUTO_FIT && abs(bmpRatio - canvasRatio) > 0.22f)

        val baseScale = if (useBlurBackdrop) {
            val blurBmp = bitmapLoader.loadBlurredBackdrop(clip.uri, bmp)
            rectF.set(0f, 0f, width.toFloat(), height.toFloat())
            backdropPaint.alpha = alpha
            canvas.drawBitmap(blurBmp, null, rectF, backdropPaint)
            solidPaint.color = Color.argb((alpha * 0.45f).toInt(), 6, 9, 14)
            canvas.drawRect(rectF, solidPaint)
            minOf(scaleX, scaleY)
        } else {
            maxOf(scaleX, scaleY)
        }

        var motionScale = 1.0f
        var panX = 0f
        var panY = 0f
        var rotationDeg = 0f
        var flashBoost = 0f

        if (clip.type == ClipType.PHOTO) {
            val e = easeInOut(progress)
            val amp = if (useBlurBackdrop) 0.55f else 1.0f
            when (clip.motionPreset) {
                PhotoMotionPreset.ZOOM_IN -> motionScale = 1.0f + 0.14f * amp * e
                PhotoMotionPreset.ZOOM_OUT -> motionScale = (1.0f + 0.14f * amp) - 0.14f * amp * e
                PhotoMotionPreset.PAN_LEFT -> {
                    motionScale = 1.0f + 0.12f * amp
                    panX = width * (0.04f - 0.08f * e) * amp
                }
                PhotoMotionPreset.PAN_RIGHT -> {
                    motionScale = 1.0f + 0.12f * amp
                    panX = width * (-0.04f + 0.08f * e) * amp
                }
                PhotoMotionPreset.DIAG_SWEEP -> {
                    motionScale = 1.0f + 0.10f * amp + 0.05f * amp * e
                    panX = width * (-0.03f + 0.06f * e) * amp
                    panY = height * (0.025f - 0.05f * e) * amp
                }
                PhotoMotionPreset.FLASH_PULSE -> {
                    motionScale = 1.02f + 0.10f * amp * e
                    if (progress < 0.14f) {
                        flashBoost = 1f - (progress / 0.14f)
                    }
                }
                PhotoMotionPreset.HEARTBEAT -> {
                    val beat = abs(sin(progress * PI * 3.0)).toFloat()
                    motionScale = 1.02f + 0.06f * amp * beat
                }
                PhotoMotionPreset.TILT_DRIFT -> {
                    motionScale = 1.0f + 0.12f * amp
                    rotationDeg = (-1.6f + 3.2f * e) * amp
                }
                PhotoMotionPreset.POP_PUNCH -> {
                    val punch = if (progress < 0.2f) (progress / 0.2f) else 1f
                    motionScale = 1.0f + 0.10f * amp * easeInOut(punch)
                }
                PhotoMotionPreset.STATIC -> motionScale = 1.0f
            }
        }

        val finalScale = baseScale * motionScale
        matrix.reset()
        matrix.postTranslate(-bmp.width / 2f, -bmp.height / 2f)
        matrix.postScale(finalScale, finalScale)
        if (rotationDeg != 0f) {
            matrix.postRotate(rotationDeg)
        }
        // Center slightly higher in 9:16 Smart Fit so lower-third doesn't cover faces!
        val verticalBias = if (useBlurBackdrop && height > width) height * 0.45f else height / 2f
        matrix.postTranslate(width / 2f + panX, verticalBias + panY)

        bitmapPaint.alpha = alpha
        bitmapPaint.colorFilter = getColorFilter(clip)

        if (useBlurBackdrop) {
            val dispW = bmp.width * baseScale
            val dispH = bmp.height * baseScale
            rectF.set(
                (width / 2f) - dispW / 2f,
                verticalBias - dispH / 2f,
                (width / 2f) + dispW / 2f,
                verticalBias + dispH / 2f
            )
            // Subtle accent border frame around fitted news photo
            solidPaint.color = Color.argb((alpha * 0.35f).toInt(), 255, 255, 255)
            canvas.drawRect(rectF.left - 1.5f, rectF.top - 1.5f, rectF.right + 1.5f, rectF.bottom + 1.5f, solidPaint)

            canvas.save()
            canvas.clipRect(rectF)
            canvas.drawBitmap(bmp, matrix, bitmapPaint)
            canvas.restore()
        } else {
            canvas.drawBitmap(bmp, matrix, bitmapPaint)
        }

        bitmapPaint.colorFilter = null
        bitmapPaint.alpha = 255

        if (flashBoost > 0.01f) {
            solidPaint.color = Color.argb((flashBoost * 185).toInt(), 255, 255, 255)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), solidPaint)
        }
    }

    private fun drawBroadcastVignette(canvas: Canvas, w: Int, h: Int) {
        val key = (w.toLong() shl 16) or h.toLong()
        if (cachedVignetteKey != key || cachedVignetteShader == null) {
            cachedVignetteShader = LinearGradient(
                0f, h * 0.55f, 0f, h.toFloat(),
                Color.TRANSPARENT,
                Color.argb(190, 5, 8, 14),
                Shader.TileMode.CLAMP
            )
            cachedVignetteKey = key
        }
        solidPaint.shader = cachedVignetteShader
        canvas.drawRect(0f, h * 0.55f, w.toFloat(), h.toFloat(), solidPaint)
        solidPaint.shader = null
    }

    private fun drawBroadcastChrome(
        canvas: Canvas,
        w: Int,
        h: Int,
        project: NewsProject,
        positionMs: Long,
        targetBitmapDim: Int,
        activeClipIndex: Int = -1,
        clipProgress: Float = 0f
    ) {
        val primary = project.primaryColorHex.toInt()
        val accent = project.accentColorHex.toInt()
        val minDim = minOf(w, h).toFloat()

        project.animatedStickers.forEach { st ->
            if (positionMs in st.startMs..st.endMs) {
                drawAnimatedStickerOverlay(canvas, w, h, st, positionMs, primary, accent)
            }
        }

        project.textOverlays.forEach { item ->
            if (positionMs in item.startMs..item.endMs) {
                drawCustomOverlay(canvas, w, h, item, primary, accent)
            }
        }

        if (project.subtitles.enabled && project.subtitles.cues.isNotEmpty()) {
            drawActiveSubtitle(canvas, w, h, project.subtitles, positionMs)
        }

        if (project.showLiveBadge && project.liveBadgeLabel.isNotBlank()) {
            val padX = w * 0.032f
            val padY = h * 0.042f
            val label = project.liveBadgeLabel.uppercase()
            textPaint.typeface = resolveTypeface(label, headlineTypeface)
            textPaint.textSize = (minDim * 0.040f).coerceAtLeast(15f)
            textPaint.textAlign = Paint.Align.LEFT
            val textW = textPaint.measureText(label)
            val dotSpace = minDim * 0.045f
            val boxW = textW + dotSpace + minDim * 0.055f
            val boxH = minDim * 0.072f

            rectF.set(padX, padY, padX + boxW, padY + boxH)
            solidPaint.color = primary
            canvas.drawRoundRect(rectF, boxH * 0.22f, boxH * 0.22f, solidPaint)

            val pulseAlpha = (140 + 115 * abs(sin(positionMs / 350.0))).toInt()
            solidPaint.color = Color.argb(pulseAlpha, 255, 255, 255)
            canvas.drawCircle(
                padX + minDim * 0.03f,
                padY + boxH / 2f,
                minDim * 0.012f,
                solidPaint
            )

            textPaint.color = Color.WHITE
            val textY = padY + boxH * 0.71f
            canvas.drawText(label, padX + dotSpace + minDim * 0.01f, textY, textPaint)
        }

        if (project.logo.enabled) {
            drawChannelLogo(canvas, w, h, project, positionMs, targetBitmapDim)
        }

        val tickerH = if (project.showTicker && project.tickerText.isNotBlank()) minDim * 0.078f else 0f

        if (project.sourceCredit.isNotBlank()) {
            val credit = project.sourceCredit.trim()
            textPaint.typeface = resolveTypeface(credit, bodyTypeface)
            textPaint.textSize = (minDim * 0.026f).coerceAtLeast(11f)
            textPaint.textAlign = Paint.Align.RIGHT
            val creditW = textPaint.measureText(credit) + minDim * 0.04f
            val creditH = minDim * 0.045f
            val baseBottom = h - tickerH - (if (project.showLowerThird) minDim * 0.22f else h * 0.03f)
            rectF.set(w - w * 0.035f - creditW, baseBottom - creditH, w - w * 0.035f, baseBottom)
            solidPaint.color = Color.argb(165, 10, 14, 22)
            canvas.drawRoundRect(rectF, creditH * 0.3f, creditH * 0.3f, solidPaint)
            textPaint.color = Color.argb(230, 226, 232, 240)
            canvas.drawText(credit, w - w * 0.035f - minDim * 0.02f, baseBottom - creditH * 0.28f, textPaint)
        }

        if (project.showLowerThird && project.headlineText.isNotBlank()) {
            drawLowerThird(canvas, w, h, project, primary, accent, tickerH)
        }
        if (tickerH > 0f) {
            drawScrollingTicker(canvas, w, h, project, primary, accent, tickerH, positionMs)
        }

        // Sleek bottom segmented step-progress indicator for Explainer / Doc Reel mode (no lower-third/ticker)
        if (project.clips.size > 1 && !project.showLowerThird && !project.showTicker && activeClipIndex >= 0) {
            val totalSegs = project.clips.size.coerceAtMost(24)
            val mappedIdx = ((activeClipIndex * totalSegs) / project.clips.size.coerceAtLeast(1)).coerceIn(0, totalSegs - 1)
            val barLeft = w * 0.06f
            val barRight = w * 0.94f
            val gap = (minDim * 0.012f).coerceIn(3f, 9f)
            val segW = ((barRight - barLeft) - gap * (totalSegs - 1)) / totalSegs
            val segH = (minDim * 0.009f).coerceIn(3f, 7f)
            val segTop = h * 0.962f
            for (s in 0 until totalSegs) {
                val sx = barLeft + s * (segW + gap)
                rectF.set(sx, segTop, sx + segW, segTop + segH)
                solidPaint.color = Color.argb(85, 255, 255, 255)
                canvas.drawRoundRect(rectF, segH * 0.5f, segH * 0.5f, solidPaint)
                if (s < mappedIdx) {
                    solidPaint.color = accent
                    canvas.drawRoundRect(rectF, segH * 0.5f, segH * 0.5f, solidPaint)
                } else if (s == mappedIdx) {
                    val fillW = (segW * clipProgress.coerceIn(0.08f, 1f))
                    rectF.set(sx, segTop, sx + fillW, segTop + segH)
                    solidPaint.color = accent
                    canvas.drawRoundRect(rectF, segH * 0.5f, segH * 0.5f, solidPaint)
                }
            }
        }

        // Sleek Cinematic Top Story Progress Bar (opt-in feature)
        if (project.showProgressBar) {
            val totalDur = project.totalDurationMs.coerceAtLeast(1000L).toFloat()
            val overallFrac = (positionMs / totalDur).coerceIn(0f, 1f)
            val barH = (minDim * 0.011f).coerceIn(4f, 9f)
            solidPaint.color = Color.argb(95, 10, 14, 24)
            canvas.drawRect(0f, 0f, w.toFloat(), barH, solidPaint)
            solidPaint.color = accent
            canvas.drawRect(0f, 0f, w * overallFrac, barH, solidPaint)
            // Glowing tip pip
            solidPaint.color = Color.WHITE
            canvas.drawCircle((w * overallFrac).coerceIn(barH, w - barH), barH * 0.5f, barH * 0.72f, solidPaint)
        }
    }

    private fun drawChannelLogo(
        canvas: Canvas,
        w: Int,
        h: Int,
        project: NewsProject,
        positionMs: Long,
        targetBitmapDim: Int
    ) {
        val logoCfg = project.logo
        val minDim = minOf(w, h).toFloat()
        val logoSize = minDim * logoCfg.sizePercent.coerceIn(0.07f, 0.28f)
        val cx = w * logoCfg.position.xNorm
        val cy = h * logoCfg.position.yNorm
        val left = (cx - logoSize / 2f).coerceIn(w * 0.025f, w - logoSize - w * 0.025f)
        val top = (cy - logoSize / 2f).coerceIn(h * 0.03f, h - logoSize - h * 0.20f)

        val pulseScale = if (logoCfg.animatedPulse) {
            1.0f + 0.025f * sin(positionMs / 500.0).toFloat()
        } else {
            1.0f
        }

        canvas.save()
        canvas.scale(pulseScale, pulseScale, left + logoSize / 2f, top + logoSize / 2f)

        val alphaInt = (logoCfg.opacity * 255).toInt().coerceIn(40, 255)
        val gifMovie = bitmapLoader.loadLogoMovieIfGif(logoCfg.customUri)
        if (gifMovie != null) {
            bitmapLoader.drawGifFrame(canvas, gifMovie, positionMs, left, top, logoSize, alphaInt)
        } else {
            val bmp: Bitmap? = bitmapLoader.loadDefaultLogoBitmap(
                customUri = logoCfg.customUri,
                targetSize = (targetBitmapDim / 3).coerceAtLeast(160)
            )
            if (bmp != null) {
                rectF.set(left, top, left + logoSize, top + logoSize)
                solidPaint.color = Color.argb((alphaInt * 0.5f).toInt(), 255, 255, 255)
                val corner = logoSize * 0.16f
                canvas.drawRoundRect(
                    left - 2f,
                    top - 2f,
                    left + logoSize + 2f,
                    top + logoSize + 2f,
                    corner,
                    corner,
                    solidPaint
                )
                bitmapPaint.alpha = alphaInt
                canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(rectF, corner, corner, Path.Direction.CW)
                canvas.clipPath(clipPath)
                canvas.drawBitmap(bmp, null, rectF, bitmapPaint)
                canvas.restore()
                bitmapPaint.alpha = 255
            }
        }

        if (logoCfg.channelTag.isNotBlank()) {
            val tag = logoCfg.channelTag.trim()
            textPaint.typeface = resolveTypeface(tag, headlineTypeface)
            textPaint.textSize = (minDim * 0.026f).coerceAtLeast(10f)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.argb(alphaInt, 255, 255, 255)
            canvas.drawText(tag, left + logoSize / 2f, top + logoSize + minDim * 0.032f, textPaint)
        }
        canvas.restore()
    }

    private fun drawLowerThird(
        canvas: Canvas,
        w: Int,
        h: Int,
        project: NewsProject,
        primary: Int,
        accent: Int,
        tickerHeight: Float
    ) {
        val minDim = minOf(w, h).toFloat()
        val marginX = w * 0.035f
        val bottomY = h - tickerHeight - h * 0.022f

        val headlineRaw = project.headlineText.trim()
        val headlineDisplay = if (headlineRaw.any { it in '\u0980'..'\u09FF' }) headlineRaw else headlineRaw.uppercase()
        val availTextW = (w - marginX * 2f - minDim * 0.09f).toInt().coerceAtLeast(80)
        val headlineSize = (minDim * 0.050f).coerceIn(14f, 54f)

        textPaint.typeface = resolveTypeface(headlineDisplay, headlineTypeface)
        textPaint.textSize = headlineSize
        textPaint.textAlign = Paint.Align.LEFT

        val layoutKey = "$headlineDisplay|$availTextW|${project.lowerThirdStyle.ordinal}|${headlineSize.toInt()}"
        val layout = if (cachedHeadlineKey == layoutKey && cachedHeadlineLayout != null) {
            cachedHeadlineLayout!!
        } else {
            StaticLayout.Builder
                .obtain(headlineDisplay, 0, headlineDisplay.length, textPaint, availTextW)
                .setAlignment(
                    if (project.lowerThirdStyle == LowerThirdStyle.BOLD_BANNER) {
                        Layout.Alignment.ALIGN_CENTER
                    } else {
                        Layout.Alignment.ALIGN_NORMAL
                    }
                )
                .setMaxLines(2)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build()
                .also {
                    cachedHeadlineKey = layoutKey
                    cachedHeadlineLayout = it
                }
        }

        val hasSub = project.subHeadlineText.isNotBlank() &&
            (project.lowerThirdStyle == LowerThirdStyle.BREAKING_BAR || project.lowerThirdStyle == LowerThirdStyle.DUAL_DECK)
        val subH = if (hasSub) minDim * 0.048f else 0f
        val padV = minDim * 0.024f
        val cardH = subH + layout.height + padV * 2f
        val topY = bottomY - cardH

        when (project.lowerThirdStyle) {
            LowerThirdStyle.BREAKING_BAR, LowerThirdStyle.DUAL_DECK -> {
                rectF.set(marginX, topY, w - marginX, bottomY)
                solidPaint.color = Color.argb(232, 13, 18, 28)
                canvas.drawRoundRect(rectF, minDim * 0.015f, minDim * 0.015f, solidPaint)

                solidPaint.color = primary
                canvas.drawRect(marginX, topY, marginX + minDim * 0.018f, bottomY, solidPaint)

                if (hasSub) {
                    solidPaint.color = accent
                    canvas.drawRect(marginX + minDim * 0.018f, topY, w - marginX, topY + subH, solidPaint)
                    textPaint.typeface = resolveTypeface(project.subHeadlineText, bodyTypeface)
                    textPaint.color = Color.rgb(12, 15, 22)
                    textPaint.textSize = (subH * 0.60f).coerceAtLeast(10f)
                    textPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(
                        project.subHeadlineText.uppercase(),
                        marginX + minDim * 0.036f,
                        topY + subH * 0.72f,
                        textPaint
                    )
                }

                layout.paint.color = Color.WHITE
                canvas.save()
                canvas.translate(marginX + minDim * 0.040f, topY + subH + padV)
                layout.draw(canvas)
                canvas.restore()
            }
            LowerThirdStyle.MINIMAL_GLASS -> {
                rectF.set(marginX, topY, w - marginX, bottomY)
                solidPaint.color = Color.argb(198, 16, 23, 36)
                canvas.drawRoundRect(rectF, minDim * 0.025f, minDim * 0.025f, solidPaint)

                solidPaint.color = accent
                canvas.drawRect(marginX, bottomY - 4f, w - marginX, bottomY, solidPaint)

                layout.paint.color = Color.WHITE
                canvas.save()
                canvas.translate(marginX + minDim * 0.035f, topY + padV)
                layout.draw(canvas)
                canvas.restore()
            }
            LowerThirdStyle.BOLD_BANNER -> {
                rectF.set(marginX, topY, w - marginX, bottomY)
                solidPaint.color = primary
                canvas.drawRoundRect(rectF, minDim * 0.018f, minDim * 0.018f, solidPaint)

                layout.paint.color = Color.WHITE
                canvas.save()
                canvas.translate(marginX + minDim * 0.045f, topY + padV)
                layout.draw(canvas)
                canvas.restore()
            }
            LowerThirdStyle.DOCUMENTARY_SLATE -> {
                rectF.set(marginX, topY, w - marginX, bottomY)
                solidPaint.color = Color.argb(215, 20, 20, 24)
                canvas.drawRect(rectF, solidPaint)
                solidPaint.color = accent
                canvas.drawRect(marginX, topY, marginX + minDim * 0.012f, bottomY, solidPaint)

                layout.paint.color = Color.WHITE
                canvas.save()
                canvas.translate(marginX + minDim * 0.035f, topY + padV)
                layout.draw(canvas)
                canvas.restore()
            }
            LowerThirdStyle.TICKER_ONLY -> {
                rectF.set(marginX, topY, w - marginX, bottomY)
                solidPaint.color = Color.argb(220, 10, 14, 22)
                canvas.drawRoundRect(rectF, minDim * 0.015f, minDim * 0.015f, solidPaint)

                layout.paint.color = Color.WHITE
                canvas.save()
                canvas.translate(marginX + minDim * 0.035f, topY + padV)
                layout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private fun drawScrollingTicker(
        canvas: Canvas,
        w: Int,
        h: Int,
        project: NewsProject,
        primary: Int,
        accent: Int,
        tickerHeight: Float,
        positionMs: Long
    ) {
        val top = h - tickerHeight
        solidPaint.color = Color.rgb(10, 13, 20)
        canvas.drawRect(0f, top, w.toFloat(), h.toFloat(), solidPaint)

        solidPaint.color = primary
        canvas.drawRect(0f, top, w.toFloat(), top + 3f, solidPaint)

        val badgeLabel = "LIVE"
        textPaint.typeface = monoTypeface
        textPaint.textSize = (tickerHeight * 0.45f).coerceAtLeast(10f)
        textPaint.textAlign = Paint.Align.CENTER
        val tagW = maxOf(w * 0.17f, textPaint.measureText(badgeLabel) + w * 0.05f)

        solidPaint.color = accent
        canvas.drawRect(0f, top, tagW, h.toFloat(), solidPaint)

        textPaint.color = Color.rgb(10, 13, 20)
        canvas.drawText(badgeLabel, tagW / 2f, top + tickerHeight * 0.67f, textPaint)

        val tickerStr = project.tickerText.ifBlank { "NEWS DESK LIVE COVERAGE • " }
        textPaint.typeface = resolveTypeface(tickerStr, bodyTypeface)
        textPaint.color = Color.WHITE
        textPaint.textSize = (tickerHeight * 0.46f).coerceAtLeast(11f)
        textPaint.textAlign = Paint.Align.LEFT

        val unitW = textPaint.measureText(tickerStr).coerceAtLeast(100f)
        val scrollPx = ((positionMs / 1000f) * (w * 0.18f)) % unitW

        canvas.save()
        canvas.clipRect(tagW, top, w.toFloat(), h.toFloat())
        var drawX = tagW + w * 0.04f - scrollPx
        while (drawX < w + unitW) {
            canvas.drawText(tickerStr, drawX, top + tickerHeight * 0.67f, textPaint)
            drawX += unitW
        }
        canvas.restore()
    }

    private fun drawAnimatedStickerOverlay(
        canvas: Canvas,
        w: Int,
        h: Int,
        st: AnimatedStickerItem,
        positionMs: Long,
        primaryColor: Int,
        accentColor: Int
    ) {
        val customGif = if (!st.customGifUri.isNullOrBlank()) {
            bitmapLoader.loadLogoMovieIfGif(st.customGifUri)
        } else {
            null
        }

        if (st.motionCardStyle != MotionCardStyle.NONE) {
            val resolvedFace = resolveTypeface(st.calloutBadge.ifBlank { st.label }, headlineTypeface)
            MotionCardRenderer.drawMotionPhotoCard(
                canvas = canvas,
                w = w,
                h = h,
                item = st,
                positionMs = positionMs,
                primaryColor = primaryColor,
                accentColor = accentColor,
                headlineFace = resolvedFace,
                monoFace = monoTypeface
            ) { cx, cy, visualSize, localMs, alpha ->
                if (customGif != null) {
                    bitmapLoader.drawGifFrame(
                        canvas = canvas,
                        movie = customGif,
                        timeMs = localMs,
                        left = cx - visualSize / 2f,
                        top = cy - visualSize / 2f,
                        size = visualSize,
                        alpha = alpha
                    )
                } else {
                    AnimatedStickerCanvasRenderer.drawSticker(
                        canvas = canvas,
                        kind = st.kind,
                        centerX = cx,
                        centerY = cy,
                        sizePx = visualSize,
                        timeMs = localMs,
                        motion = st.motion,
                        alpha = alpha,
                        applyMotion = true,
                        labelText = st.label,
                        typeface = resolveTypeface(st.label, headlineTypeface),
                        catalogId = st.catalogId
                    )
                }
            }
            return
        }

        val minDim = minOf(w, h).toFloat()
        val stickerSize = (minDim * 0.28f * st.scale.coerceIn(0.4f, 2.2f)).coerceIn(36f, minDim * 0.65f)
        val cx = w * st.xNorm.coerceIn(0.10f, 0.90f)
        val cy = h * st.yNorm.coerceIn(0.12f, 0.80f)
        val localTimeMs = (positionMs - st.startMs).coerceAtLeast(0L)

        if (customGif != null) {
            bitmapLoader.drawGifFrame(
                canvas = canvas,
                movie = customGif,
                timeMs = localTimeMs,
                left = cx - stickerSize / 2f,
                top = cy - stickerSize / 2f,
                size = stickerSize,
                alpha = 255
            )
        } else {
            AnimatedStickerCanvasRenderer.drawSticker(
                canvas = canvas,
                kind = st.kind,
                centerX = cx,
                centerY = cy,
                sizePx = stickerSize,
                timeMs = localTimeMs,
                motion = st.motion,
                alpha = 255,
                applyMotion = true,
                labelText = st.label,
                typeface = resolveTypeface(st.label, headlineTypeface),
                catalogId = st.catalogId
            )
        }

        // Documentary Callout Context Pill Badge above animated visual
        if (st.calloutBadge.isNotBlank()) {
            val badgeText = st.calloutBadge
            textPaint.typeface = resolveTypeface(badgeText, headlineTypeface)
            textPaint.textSize = (minDim * 0.032f).coerceIn(11f, 36f)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.style = Paint.Style.FILL
            val maxBadgeW = w * 0.72f
            val measuredW = textPaint.measureText(badgeText)
            if (measuredW > maxBadgeW && measuredW > 1f) {
                textPaint.textSize *= (maxBadgeW / measuredW)
            }
            val padH = textPaint.textSize * 0.62f
            val padV = textPaint.textSize * 0.34f
            val pillW = textPaint.measureText(badgeText) + padH * 2f
            val pillH = textPaint.textSize + padV * 2f
            val pillCy = (cy - stickerSize * 0.56f).coerceIn(pillH * 0.7f, h * 0.72f)
            val pillCx = cx.coerceIn(pillW * 0.54f, w - pillW * 0.54f)

            rectF.set(pillCx - pillW / 2f, pillCy - pillH / 2f, pillCx + pillW / 2f, pillCy + pillH / 2f)
            solidPaint.color = Color.argb(230, 15, 23, 42)
            canvas.drawRoundRect(rectF, pillH * 0.45f, pillH * 0.45f, solidPaint)

            strokePaint.color = if (st.isNegated) Color.rgb(239, 68, 68) else Color.rgb(56, 189, 248)
            strokePaint.strokeWidth = (minDim * 0.004f).coerceAtLeast(1.8f)
            canvas.drawRoundRect(rectF, pillH * 0.45f, pillH * 0.45f, strokePaint)

            textPaint.color = Color.WHITE
            canvas.drawText(badgeText, pillCx, pillCy + textPaint.textSize * 0.34f, textPaint)
        }

        // Semantic Negation / Rejection Red X overlay for "না / নয় / যায়নি / বন্ধ / denied"
        if (st.isNegated) {
            val rx = (cx + stickerSize * 0.34f).coerceAtMost(w - minDim * 0.08f)
            val ry = (cy - stickerSize * 0.34f).coerceAtLeast(minDim * 0.08f)
            val badgeR = (stickerSize * 0.19f).coerceIn(13f, minDim * 0.09f)

            solidPaint.color = Color.argb(90, 239, 68, 68)
            canvas.drawCircle(rx, ry, badgeR * 1.32f, solidPaint)

            solidPaint.color = Color.rgb(220, 38, 38)
            canvas.drawCircle(rx, ry, badgeR, solidPaint)

            strokePaint.color = Color.WHITE
            strokePaint.strokeWidth = (badgeR * 0.22f).coerceAtLeast(2f)
            val arm = badgeR * 0.46f
            canvas.drawLine(rx - arm, ry - arm, rx + arm, ry + arm, strokePaint)
            canvas.drawLine(rx + arm, ry - arm, rx - arm, ry + arm, strokePaint)
        }
    }

    private fun drawCustomOverlay(
        canvas: Canvas,
        w: Int,
        h: Int,
        item: com.example.model.TextOverlayItem,
        primary: Int,
        accent: Int
    ) {
        val minDim = minOf(w, h).toFloat()
        textPaint.typeface = resolveTypeface(item.text, headlineTypeface)
        textPaint.textSize = (minDim * 0.052f * item.scale).coerceIn(14f, 84f)
        textPaint.textAlign = Paint.Align.CENTER

        val textW = textPaint.measureText(item.text)
        val padH = minDim * 0.032f
        val padV = minDim * 0.018f
        val cx = w * item.xNorm.coerceIn(0.12f, 0.88f)
        val cy = h * item.yNorm.coerceIn(0.12f, 0.80f)
        val boxW = textW + padH * 2f
        val boxH = textPaint.textSize + padV * 2f

        rectF.set(cx - boxW / 2f, cy - boxH / 2f, cx + boxW / 2f, cy + boxH / 2f)
        when (item.style) {
            OverlayStyle.RED_PILL -> {
                solidPaint.color = primary
                canvas.drawRoundRect(rectF, boxH * 0.35f, boxH * 0.35f, solidPaint)
            }
            OverlayStyle.DARK_BOX -> {
                solidPaint.color = Color.argb(210, 12, 16, 26)
                canvas.drawRoundRect(rectF, boxH * 0.2f, boxH * 0.2f, solidPaint)
            }
            OverlayStyle.AMBER_TAG -> {
                solidPaint.color = accent
                canvas.drawRoundRect(rectF, boxH * 0.2f, boxH * 0.2f, solidPaint)
            }
            OverlayStyle.CLEAN_SHADOW -> {
                textPaint.color = Color.argb(180, 0, 0, 0)
                canvas.drawText(item.text, cx + 2f, cy + textPaint.textSize * 0.35f + 2f, textPaint)
            }
            OverlayStyle.NEON_SLAM -> {
                solidPaint.color = Color.argb(228, 8, 16, 32)
                canvas.drawRoundRect(rectF, boxH * 0.28f, boxH * 0.28f, solidPaint)
                strokePaint.color = Color.rgb(6, 182, 212)
                strokePaint.strokeWidth = (minDim * 0.005f).coerceAtLeast(2f)
                canvas.drawRoundRect(rectF, boxH * 0.28f, boxH * 0.28f, strokePaint)
                textPaint.color = Color.argb(160, 236, 72, 153)
                canvas.drawText(item.text, cx + 2.5f, cy + textPaint.textSize * 0.35f + 2f, textPaint)
            }
            OverlayStyle.ROAST_STAMP -> {
                canvas.save()
                canvas.rotate(-2.5f, cx, cy)
                solidPaint.color = Color.argb(238, 190, 18, 60)
                canvas.drawRoundRect(rectF, boxH * 0.22f, boxH * 0.22f, solidPaint)
                strokePaint.color = Color.rgb(250, 204, 21)
                strokePaint.strokeWidth = (minDim * 0.005f).coerceAtLeast(2f)
                canvas.drawRoundRect(rectF, boxH * 0.22f, boxH * 0.22f, strokePaint)
                textPaint.color = Color.rgb(250, 204, 21)
                canvas.drawText(item.text, cx, cy + textPaint.textSize * 0.35f, textPaint)
                canvas.restore()
                return
            }
        }

        textPaint.color = if (item.style == OverlayStyle.AMBER_TAG) Color.rgb(12, 15, 22) else item.textColorArgb.toInt()
        canvas.drawText(item.text, cx, cy + textPaint.textSize * 0.35f, textPaint)
    }

    private fun drawActiveSubtitle(
        canvas: Canvas,
        w: Int,
        h: Int,
        sub: SubtitleStyleConfig,
        positionMs: Long
    ) {
        val cue = sub.cues.firstOrNull { positionMs in it.startMs..it.endMs } ?: return
        val cueDur = (cue.endMs - cue.startMs).coerceAtLeast(300L).toFloat()
        val elapsedMs = (positionMs - cue.startMs).coerceAtLeast(0L).toFloat()
        val progress = (elapsedMs / cueDur).coerceIn(0f, 1f)

        val baseTypeface = when (sub.font) {
            SubtitleFontOption.HIND_SILIGURI -> bengaliTypeface
            SubtitleFontOption.BARLOW_CONDENSED -> headlineTypeface
            SubtitleFontOption.PLUS_JAKARTA -> bodyTypeface
            SubtitleFontOption.JETBRAINS_MONO -> monoTypeface
        }
        val resolvedFace = resolveTypeface(cue.text, baseTypeface)
        val minDim = minOf(w, h).toFloat()
        val baseTextSize = (minDim * 0.048f * sub.fontSizeScale.coerceIn(0.65f, 1.65f)).coerceIn(13f, 76f)

        // Animation state
        var animAlpha = 1f
        var animScale = 1f
        var animOffsetY = 0f
        var visibleWordRatio = 1f
        var activeWordIdx = -1

        val rawWords = cue.text.replace('\n', ' ').trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (rawWords.isEmpty()) return

        when (sub.animation) {
            SubtitleAnimation.NONE -> Unit
            SubtitleAnimation.POP_IN -> {
                val t = (elapsedMs / 180f).coerceIn(0f, 1f)
                animScale = if (t < 0.65f) {
                    0.82f + (t / 0.65f) * 0.25f
                } else {
                    1.07f - ((t - 0.65f) / 0.35f) * 0.07f
                }
                animAlpha = (elapsedMs / 100f).coerceIn(0f, 1f)
            }
            SubtitleAnimation.FADE -> {
                val fadeIn = (elapsedMs / 200f).coerceIn(0f, 1f)
                val fadeOut = ((cue.endMs - positionMs).coerceAtLeast(0L) / 180f).coerceIn(0f, 1f)
                animAlpha = minOf(fadeIn, fadeOut)
            }
            SubtitleAnimation.SLIDE_UP -> {
                val t = easeInOut((elapsedMs / 220f).coerceIn(0f, 1f))
                animOffsetY = (1f - t) * (minDim * 0.045f)
                animAlpha = t
            }
            SubtitleAnimation.TYPEWRITER -> {
                visibleWordRatio = (progress * 1.15f).coerceIn(0.12f, 1f)
            }
            SubtitleAnimation.WORD_HIGHLIGHT -> {
                activeWordIdx = (progress * rawWords.size).toInt().coerceIn(0, rawWords.size - 1)
            }
            SubtitleAnimation.GLITCH_FLICKER -> {
                val flick = sin(elapsedMs * 0.045f)
                animScale = if (elapsedMs < 140f) 1.08f else 1.0f + 0.02f * flick
                animOffsetY = if (elapsedMs < 120f) flick * (minDim * 0.008f) else 0f
                activeWordIdx = (progress * rawWords.size).toInt().coerceIn(0, rawWords.size - 1)
            }
            SubtitleAnimation.BOUNCE_WORD -> {
                val t = (elapsedMs / 160f).coerceIn(0f, 1f)
                animScale = 0.88f + 0.16f * sin(t * PI).toFloat()
                activeWordIdx = (progress * rawWords.size).toInt().coerceIn(0, rawWords.size - 1)
            }
        }
        if ((sub.preset == SubtitlePresetStyle.DOC_WORD_BOX ||
                sub.preset == SubtitlePresetStyle.KINETIC_NEON ||
                sub.preset == SubtitlePresetStyle.ROAST_CRIMSON) &&
            sub.animation != SubtitleAnimation.TYPEWRITER
        ) {
            activeWordIdx = (progress * rawWords.size).toInt().coerceIn(0, rawWords.size - 1)
        }

        val shownWords = if (sub.animation == SubtitleAnimation.TYPEWRITER) {
            val count = (rawWords.size * visibleWordRatio).toInt().coerceIn(1, rawWords.size)
            rawWords.take(count)
        } else {
            rawWords
        }

        textPaint.typeface = resolvedFace
        textPaint.textSize = baseTextSize
        textPaint.textAlign = Paint.Align.CENTER

        val maxLineW = w * 0.84f
        val subCacheKey = "${cue.text}|${shownWords.size}|${sub.lineMode.ordinal}|${sub.font.ordinal}|${(sub.fontSizeScale * 100).toInt()}|${maxLineW.toInt()}"
        val lines: List<List<Pair<String, Int>>> = if (cachedSubKey == subCacheKey && cachedSubLines.isNotEmpty()) {
            cachedSubLines
        } else {
            buildSubtitleLines(
                originalText = cue.text,
                shownWords = shownWords,
                lineMode = sub.lineMode,
                maxLineWidthPx = maxLineW
            ).also {
                cachedSubKey = subCacheKey
                cachedSubLines = it
            }
        }
        if (lines.isEmpty()) return

        val centerX = w / 2f
        val anchorY = h * sub.yNorm.coerceIn(0.14f, 0.86f) + animOffsetY
        val lineSpacing = baseTextSize * 1.26f
        val totalBlockH = lines.size * lineSpacing

        canvas.save()
        canvas.scale(animScale, animScale, centerX, anchorY)

        val alphaInt = (animAlpha * 255).toInt().coerceIn(0, 255)
        val textColor = applyAlpha(sub.textColorArgb.toInt(), alphaInt)
        val highlightColor = applyAlpha(sub.highlightColorArgb.toInt(), alphaInt)
        val strokeColor = applyAlpha(sub.strokeColorArgb.toInt(), alphaInt)

        // Block-level container presets (Chat Bubbles, Ghosted, Quiet Headline)
        val maxRenderedLineW = lines.maxOf { lineWords ->
            val str = lineWords.joinToString(" ") { it.first }
            textPaint.measureText(str)
        }

        if (sub.preset == SubtitlePresetStyle.CHAT_BUBBLES ||
            sub.preset == SubtitlePresetStyle.GHOSTED ||
            sub.preset == SubtitlePresetStyle.QUIET_HEADLINE ||
            sub.preset == SubtitlePresetStyle.DOC_WORD_BOX ||
            sub.preset == SubtitlePresetStyle.KINETIC_NEON ||
            sub.preset == SubtitlePresetStyle.ROAST_CRIMSON
        ) {
            val padH = baseTextSize * 0.65f
            val padV = baseTextSize * 0.34f
            val topB = anchorY - totalBlockH / 2f - padV
            val botB = anchorY + totalBlockH / 2f + padV - (lineSpacing - baseTextSize) * 0.4f
            rectF.set(centerX - maxRenderedLineW / 2f - padH, topB, centerX + maxRenderedLineW / 2f + padH, botB)

            solidPaint.color = when (sub.preset) {
                SubtitlePresetStyle.CHAT_BUBBLES -> highlightColor
                SubtitlePresetStyle.GHOSTED -> Color.argb((alphaInt * 0.78f).toInt(), 14, 17, 24)
                SubtitlePresetStyle.QUIET_HEADLINE -> Color.argb((alphaInt * 0.88f).toInt(), 18, 22, 30)
                SubtitlePresetStyle.DOC_WORD_BOX -> Color.argb((alphaInt * 0.88f).toInt(), 12, 16, 26)
                SubtitlePresetStyle.KINETIC_NEON -> Color.argb((alphaInt * 0.88f).toInt(), 8, 18, 36)
                SubtitlePresetStyle.ROAST_CRIMSON -> Color.argb((alphaInt * 0.90f).toInt(), 36, 8, 16)
                else -> highlightColor
            }
            val radius = when (sub.preset) {
                SubtitlePresetStyle.CHAT_BUBBLES -> (botB - topB) * 0.46f
                SubtitlePresetStyle.GHOSTED, SubtitlePresetStyle.DOC_WORD_BOX,
                SubtitlePresetStyle.KINETIC_NEON, SubtitlePresetStyle.ROAST_CRIMSON -> baseTextSize * 0.38f
                else -> baseTextSize * 0.16f
            }
            canvas.drawRoundRect(rectF, radius, radius, solidPaint)
            if (sub.preset == SubtitlePresetStyle.DOC_WORD_BOX ||
                sub.preset == SubtitlePresetStyle.KINETIC_NEON ||
                sub.preset == SubtitlePresetStyle.ROAST_CRIMSON
            ) {
                strokePaint.color = when (sub.preset) {
                    SubtitlePresetStyle.ROAST_CRIMSON -> Color.argb((alphaInt * 0.65f).toInt(), 244, 63, 94)
                    SubtitlePresetStyle.KINETIC_NEON -> Color.argb((alphaInt * 0.65f).toInt(), 6, 182, 212)
                    else -> Color.argb((alphaInt * 0.48f).toInt(), 56, 189, 248)
                }
                strokePaint.strokeWidth = (baseTextSize * 0.06f).coerceAtLeast(1.5f)
                canvas.drawRoundRect(rectF, radius, radius, strokePaint)
            }
        }

        val startTopY = anchorY - totalBlockH / 2f + baseTextSize * 0.88f

        lines.forEachIndexed { lineIdx, wordPairs ->
            val scaleFactor = if (sub.preset == SubtitlePresetStyle.RANDOM_SCALE) {
                if (lineIdx % 2 == 0) 1.14f else 0.88f
            } else {
                1.0f
            }
            textPaint.textSize = baseTextSize * scaleFactor
            val lineText = wordPairs.joinToString(" ") { it.first }
            val lineW = textPaint.measureText(lineText)
            val baselineY = startTopY + lineIdx * lineSpacing

            // Per-line Highlighter Pen marker strip (exactly like screenshot)
            if (sub.preset == SubtitlePresetStyle.HIGHLIGHTER_PEN) {
                val padX = baseTextSize * 0.34f
                val markerTop = baselineY - textPaint.textSize * 0.88f
                val markerBot = baselineY + textPaint.textSize * 0.24f
                rectF.set(centerX - lineW / 2f - padX, markerTop, centerX + lineW / 2f + padX, markerBot)
                solidPaint.color = highlightColor
                canvas.save()
                val tilt = if (lineIdx % 2 == 0) -0.9f else 0.7f
                canvas.rotate(tilt, centerX, (markerTop + markerBot) / 2f)
                canvas.drawRoundRect(rectF, baseTextSize * 0.18f, baseTextSize * 0.18f, solidPaint)
                canvas.restore()
            }

            if ((sub.animation == SubtitleAnimation.WORD_HIGHLIGHT ||
                    sub.animation == SubtitleAnimation.BOUNCE_WORD ||
                    sub.animation == SubtitleAnimation.GLITCH_FLICKER ||
                    sub.preset == SubtitlePresetStyle.DOC_WORD_BOX ||
                    sub.preset == SubtitlePresetStyle.KINETIC_NEON ||
                    sub.preset == SubtitlePresetStyle.ROAST_CRIMSON) && activeWordIdx >= 0
            ) {
                // Draw word by word so active spoken word pops with highlight
                val spaceW = textPaint.measureText(" ")
                var cursorX = centerX - lineW / 2f
                textPaint.textAlign = Paint.Align.LEFT
                wordPairs.forEachIndexed { wIdx, (word, globalWordIdx) ->
                    val wWidth = textPaint.measureText(word)
                    val isHot = globalWordIdx == activeWordIdx
                    if (isHot && sub.preset != SubtitlePresetStyle.HIGHLIGHTER_PEN) {
                        rectF.set(
                            cursorX - baseTextSize * 0.16f,
                            baselineY - textPaint.textSize * 0.86f,
                            cursorX + wWidth + baseTextSize * 0.16f,
                            baselineY + textPaint.textSize * 0.22f
                        )
                        solidPaint.color = highlightColor
                        canvas.drawRoundRect(rectF, baseTextSize * 0.22f, baseTextSize * 0.22f, solidPaint)
                    }
                    val wordTextColor = when {
                        isHot && (sub.preset == SubtitlePresetStyle.DOC_WORD_BOX || sub.preset == SubtitlePresetStyle.KINETIC_NEON) ->
                            Color.argb(alphaInt, 10, 13, 20)
                        isHot && sub.preset == SubtitlePresetStyle.ROAST_CRIMSON ->
                            Color.argb(alphaInt, 250, 204, 21)
                        isHot && sub.preset == SubtitlePresetStyle.HIGHLIGHTER_PEN ->
                            Color.argb(alphaInt, 250, 204, 21)
                        else -> textColor
                    }
                    drawStyledSubtitleRun(
                        canvas = canvas,
                        text = word,
                        x = cursorX,
                        y = baselineY,
                        preset = sub.preset,
                        textColor = wordTextColor,
                        strokeColor = strokeColor,
                        alphaInt = alphaInt
                    )
                    cursorX += wWidth + (if (wIdx < wordPairs.lastIndex) spaceW else 0f)
                }
                textPaint.textAlign = Paint.Align.CENTER
            } else {
                textPaint.textAlign = Paint.Align.CENTER
                drawStyledSubtitleRun(
                    canvas = canvas,
                    text = lineText,
                    x = centerX,
                    y = baselineY,
                    preset = sub.preset,
                    textColor = textColor,
                    strokeColor = strokeColor,
                    alphaInt = alphaInt
                )
            }
        }

        canvas.restore()
    }

    private fun drawStyledSubtitleRun(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        preset: SubtitlePresetStyle,
        textColor: Int,
        strokeColor: Int,
        alphaInt: Int
    ) {
        when (preset) {
            SubtitlePresetStyle.HEAVY,
            SubtitlePresetStyle.MINIMAL,
            SubtitlePresetStyle.RANDOM_SCALE,
            SubtitlePresetStyle.MEME_IMPACT -> {
                textPaint.style = Paint.Style.STROKE
                textPaint.strokeJoin = Paint.Join.ROUND
                textPaint.strokeWidth = textPaint.textSize * (if (preset == SubtitlePresetStyle.HEAVY || preset == SubtitlePresetStyle.MEME_IMPACT) 0.19f else 0.11f)
                textPaint.color = strokeColor
                canvas.drawText(text, x, y, textPaint)
                textPaint.style = Paint.Style.FILL
                textPaint.color = textColor
                canvas.drawText(text, x, y, textPaint)
            }
            SubtitlePresetStyle.CLASSIC_REVEAL -> {
                textPaint.style = Paint.Style.FILL
                textPaint.color = Color.argb((alphaInt * 0.78f).toInt(), 0, 0, 0)
                canvas.drawText(text, x + 2.5f, y + 3f, textPaint)
                textPaint.color = textColor
                canvas.drawText(text, x, y, textPaint)
            }
            else -> {
                textPaint.style = Paint.Style.FILL
                textPaint.color = Color.argb((alphaInt * 0.55f).toInt(), 0, 0, 0)
                canvas.drawText(text, x + 1.5f, y + 2f, textPaint)
                textPaint.color = textColor
                canvas.drawText(text, x, y, textPaint)
            }
        }
    }

    private fun buildSubtitleLines(
        originalText: String,
        shownWords: List<String>,
        lineMode: SubtitleLineMode,
        maxLineWidthPx: Float
    ): List<List<Pair<String, Int>>> {
        if (lineMode == SubtitleLineMode.MONOLINE) {
            // Single clean line (trim slightly if extremely long)
            val result = mutableListOf<Pair<String, Int>>()
            var running = ""
            shownWords.forEachIndexed { idx, w ->
                val candidate = if (running.isEmpty()) w else "$running $w"
                if (textPaint.measureText(candidate) <= maxLineWidthPx * 1.05f || result.isEmpty()) {
                    running = candidate
                    result.add(w to idx)
                }
            }
            return listOf(result)
        }

        // Preserve explicit SRT line breaks if ALL mode and <= 3 lines fit, otherwise smart wrap into 2-3 balanced lines
        if (lineMode == SubtitleLineMode.ALL && originalText.contains('\n')) {
            val rawLines = originalText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val out = mutableListOf<List<Pair<String, Int>>>()
            var globalIdx = 0
            for (ln in rawLines) {
                val words = ln.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
                val linePairs = mutableListOf<Pair<String, Int>>()
                for (w in words) {
                    if (globalIdx < shownWords.size) {
                        linePairs.add(shownWords[globalIdx] to globalIdx)
                        globalIdx++
                    }
                }
                if (linePairs.isNotEmpty()) out.add(linePairs)
            }
            if (out.isNotEmpty()) return out
        }

        val lines = mutableListOf<MutableList<Pair<String, Int>>>()
        var currentLine = mutableListOf<Pair<String, Int>>()
        var currentStr = ""
        shownWords.forEachIndexed { idx, word ->
            val candidate = if (currentStr.isEmpty()) word else "$currentStr $word"
            if (currentLine.isNotEmpty() && textPaint.measureText(candidate) > maxLineWidthPx * 0.88f) {
                lines.add(currentLine)
                currentLine = mutableListOf(word to idx)
                currentStr = word
            } else {
                currentLine.add(word to idx)
                currentStr = candidate
            }
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)
        return lines
    }

    private fun applyAlpha(argb: Int, alpha: Int): Int {
        val origA = Color.alpha(argb)
        val combined = (origA * alpha) / 255
        return Color.argb(combined, Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    private fun easeInOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
