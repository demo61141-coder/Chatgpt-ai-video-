package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import com.example.model.AnimatedStickerItem
import com.example.model.MotionCardStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Zero-Allocation Canvas Motion Graphics Photo Card Renderer.
 * Wraps animated vector elements / GIFs in high-retention editorial Photo Cards,
 * Glass Viewfinder frames, Tactical HUD cards, and Spotlight cards with crisp enter/exit motion.
 */
object MotionCardRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val rectF = RectF()
    private val innerRectF = RectF()
    private val clipPath = Path()
    private val gradientCache = HashMap<Long, LinearGradient>(32)

    private fun getCachedGradient(topCol: Int, botCol: Int, y0: Float, y1: Float): LinearGradient {
        val key = (topCol.toLong() shl 32) xor (botCol.toLong() and 0xFFFFFFFFL) xor ((y1 - y0).toLong() shl 12)
        return gradientCache[key] ?: LinearGradient(
            0f, y0, 0f, y1,
            topCol,
            botCol,
            Shader.TileMode.CLAMP
        ).also {
            if (gradientCache.size >= 40) gradientCache.clear()
            gradientCache[key] = it
        }
    }

    fun drawMotionPhotoCard(
        canvas: Canvas,
        w: Int,
        h: Int,
        item: AnimatedStickerItem,
        positionMs: Long,
        primaryColor: Int,
        accentColor: Int,
        headlineFace: Typeface,
        monoFace: Typeface,
        drawInnerVisual: (cx: Float, cy: Float, visualSize: Float, localMs: Long, alpha: Int) -> Unit
    ) {
        val minDim = minOf(w, h).toFloat()
        val totalDur = (item.endMs - item.startMs).coerceAtLeast(600L).toFloat()
        val localMs = (positionMs - item.startMs).coerceAtLeast(0L)
        val remainingMs = (item.endMs - positionMs).coerceAtLeast(0L)
        val t = localMs / 1000f

        // Smooth punch-in spring (first 240ms) + clean snappy exit (last 130ms)
        val enterP = (localMs / 240f).coerceIn(0f, 1f)
        val exitP = (remainingMs / 130f).coerceIn(0f, 1f)
        val easedEnter = if (enterP < 0.72f) {
            val u = enterP / 0.72f
            0.78f + 0.28f * (1f - (1f - u) * (1f - u))
        } else {
            val u = (enterP - 0.72f) / 0.28f
            1.06f - 0.06f * u
        }
        val animScale = easedEnter * (0.88f + 0.12f * exitP)
        val animAlpha = (255 * (enterP / 0.45f).coerceIn(0f, 1f) * exitP).toInt().coerceIn(0, 255)
        val enterSlideY = (1f - enterP) * minDim * 0.045f

        val baseScale = item.scale.coerceIn(0.6f, 1.85f)
        val cardW = (minDim * 0.62f * baseScale).coerceIn(minDim * 0.36f, w * 0.86f)
        val cardH = (cardW * 0.82f).coerceIn(minDim * 0.30f, h * 0.56f)

        val floatY = sin(t * 2.7f) * minDim * 0.010f
        val cx = w * item.xNorm.coerceIn(0.18f, 0.82f)
        val cy = h * item.yNorm.coerceIn(0.18f, 0.72f) + enterSlideY + floatY

        canvas.save()
        canvas.scale(animScale, animScale, cx, cy)

        val left = cx - cardW / 2f
        val top = cy - cardH / 2f
        val right = cx + cardW / 2f
        val bottom = cy + cardH / 2f
        val radius = cardW * 0.08f
        rectF.set(left, top, right, bottom)

        // Drop shadow glow behind the card
        fillPaint.color = Color.argb((animAlpha * 0.42f).toInt(), 2, 6, 14)
        innerRectF.set(left - 4f, top + 6f, right + 4f, bottom + 12f)
        canvas.drawRoundRect(innerRectF, radius * 1.1f, radius * 1.1f, fillPaint)

        // Card Surface Backdrop based on MotionCardStyle
        val (cardTop, cardBot, rimColor) = when (item.motionCardStyle) {
            MotionCardStyle.GLASS_PHOTO_CARD -> Triple(
                Color.argb((animAlpha * 0.90f).toInt(), 16, 26, 46),
                Color.argb((animAlpha * 0.94f).toInt(), 9, 14, 26),
                Color.rgb(56, 189, 248)
            )
            MotionCardStyle.EDITORIAL_FRAME -> Triple(
                Color.argb((animAlpha * 0.93f).toInt(), 22, 16, 28),
                Color.argb((animAlpha * 0.96f).toInt(), 10, 12, 20),
                if (item.isNegated) Color.rgb(239, 68, 68) else accentColor
            )
            MotionCardStyle.TACTICAL_HUD_CARD -> Triple(
                Color.argb((animAlpha * 0.92f).toInt(), 10, 28, 30),
                Color.argb((animAlpha * 0.95f).toInt(), 6, 14, 18),
                Color.rgb(16, 185, 129)
            )
            MotionCardStyle.SPLIT_SPOTLIGHT_CARD -> Triple(
                Color.argb((animAlpha * 0.90f).toInt(), 24, 20, 48),
                Color.argb((animAlpha * 0.95f).toInt(), 10, 11, 24),
                primaryColor
            )
            MotionCardStyle.ROAST_MEME_CARD -> Triple(
                Color.argb((animAlpha * 0.94f).toInt(), 48, 12, 20),
                Color.argb((animAlpha * 0.97f).toInt(), 18, 6, 12),
                Color.rgb(249, 115, 22)
            )
            MotionCardStyle.COMIC_POP_CARD -> Triple(
                Color.argb((animAlpha * 0.93f).toInt(), 54, 20, 74),
                Color.argb((animAlpha * 0.96f).toInt(), 20, 10, 38),
                Color.rgb(250, 204, 21)
            )
            MotionCardStyle.DOC_CHRONICLE_CARD -> Triple(
                Color.argb((animAlpha * 0.93f).toInt(), 36, 26, 18),
                Color.argb((animAlpha * 0.96f).toInt(), 14, 12, 10),
                Color.rgb(245, 158, 11)
            )
            MotionCardStyle.CYBER_KINETIC_CARD -> Triple(
                Color.argb((animAlpha * 0.92f).toInt(), 10, 28, 52),
                Color.argb((animAlpha * 0.96f).toInt(), 6, 12, 26),
                Color.rgb(6, 182, 212)
            )
            MotionCardStyle.LUXURY_GOLD_CARD -> Triple(
                Color.argb((animAlpha * 0.95f).toInt(), 38, 28, 12),
                Color.argb((animAlpha * 0.98f).toInt(), 12, 10, 8),
                Color.rgb(250, 204, 21)
            )
            MotionCardStyle.NEON_GLASS_HOLO -> Triple(
                Color.argb((animAlpha * 0.91f).toInt(), 34, 16, 62),
                Color.argb((animAlpha * 0.95f).toInt(), 8, 22, 46),
                Color.rgb(236, 72, 153)
            )
            MotionCardStyle.NONE -> Triple(
                Color.argb(animAlpha, 14, 18, 28),
                Color.argb(animAlpha, 8, 12, 20),
                Color.rgb(56, 189, 248)
            )
        }

        fillPaint.shader = getCachedGradient(cardTop, cardBot, top, bottom)
        canvas.drawRoundRect(rectF, radius, radius, fillPaint)
        fillPaint.shader = null

        // Subtle inner grid + diagonal shimmer sweep clipped inside the photo card
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(rectF, radius, radius, Path.Direction.CW)
        canvas.clipPath(clipPath)

        // Internal animated shimmer highlight streak
        val shimmerCycle = ((localMs % 1900L) / 1900f)
        val shimmerX = left - cardW * 0.35f + (cardW * 1.7f) * shimmerCycle
        strokePaint.color = Color.argb((animAlpha * 0.14f).toInt(), 255, 255, 255)
        strokePaint.strokeWidth = cardW * 0.12f
        canvas.drawLine(shimmerX, top - 10f, shimmerX - cardW * 0.28f, bottom + 10f, strokePaint)

        // Style-specific interior polish
        when (item.motionCardStyle) {
            MotionCardStyle.EDITORIAL_FRAME -> {
                // Bold Crimson/Amber editorial accent stripe on left edge + top highlight bar
                fillPaint.color = applyColorAlpha(if (item.isNegated) Color.rgb(220, 38, 38) else primaryColor, animAlpha)
                canvas.drawRect(left, top, left + cardW * 0.038f, bottom, fillPaint)
            }
            MotionCardStyle.TACTICAL_HUD_CARD -> {
                // Animated horizontal scanner beam
                val scanY = top + ((t * 0.55f) % 1f) * cardH
                strokePaint.color = Color.argb((animAlpha * 0.36f).toInt(), 52, 211, 153)
                strokePaint.strokeWidth = (cardH * 0.015f).coerceAtLeast(2f)
                canvas.drawLine(left, scanY, right, scanY, strokePaint)
            }
            MotionCardStyle.SPLIT_SPOTLIGHT_CARD -> {
                // Dual glowing spotlight disc behind the center subject
                val glow = 0.78f + 0.22f * abs(sin(t * 3.8f))
                fillPaint.color = applyColorAlpha(rimColor, (animAlpha * 0.22f * glow).toInt())
                canvas.drawCircle(cx, cy - cardH * 0.06f, cardW * 0.33f, fillPaint)
                fillPaint.color = Color.argb((animAlpha * 0.14f).toInt(), 255, 255, 255)
                canvas.drawCircle(cx, cy - cardH * 0.06f, cardW * 0.22f, fillPaint)
            }
            MotionCardStyle.ROAST_MEME_CARD -> {
                // Bold fiery top/bottom danger bars + crimson flame halo
                fillPaint.color = Color.argb((animAlpha * 0.24f).toInt(), 239, 68, 68)
                canvas.drawCircle(cx, cy - cardH * 0.04f, cardW * 0.34f, fillPaint)
                fillPaint.color = Color.argb(animAlpha, 225, 29, 72)
                canvas.drawRect(left, top, right, top + cardH * 0.025f, fillPaint)
            }
            MotionCardStyle.COMIC_POP_CARD -> {
                // Vibrant yellow comic halftone glow
                val popR = cardW * (0.28f + 0.04f * abs(sin(t * 5f)))
                fillPaint.color = Color.argb((animAlpha * 0.22f).toInt(), 250, 204, 21)
                canvas.drawCircle(cx, cy - cardH * 0.05f, popR, fillPaint)
            }
            MotionCardStyle.DOC_CHRONICLE_CARD -> {
                // Archival side-rule timeline bar
                fillPaint.color = Color.argb((animAlpha * 0.85f).toInt(), 245, 158, 11)
                canvas.drawRect(right - cardW * 0.028f, top, right, bottom, fillPaint)
                fillPaint.color = Color.argb((animAlpha * 0.14f).toInt(), 251, 191, 36)
                canvas.drawCircle(cx, cy - cardH * 0.05f, cardW * 0.32f, fillPaint)
            }
            MotionCardStyle.CYBER_KINETIC_CARD -> {
                // Neon cyan dual corner halo
                fillPaint.color = Color.argb((animAlpha * 0.18f).toInt(), 6, 182, 212)
                canvas.drawCircle(cx, cy - cardH * 0.05f, cardW * 0.34f, fillPaint)
            }
            MotionCardStyle.LUXURY_GOLD_CARD -> {
                // Brushed gold aura + dual metallic side rules
                fillPaint.color = Color.argb((animAlpha * 0.22f).toInt(), 250, 204, 21)
                canvas.drawCircle(cx, cy - cardH * 0.05f, cardW * 0.34f, fillPaint)
                fillPaint.color = Color.argb((animAlpha * 0.90f).toInt(), 245, 158, 11)
                canvas.drawRect(left, top, left + cardW * 0.025f, bottom, fillPaint)
                canvas.drawRect(right - cardW * 0.025f, top, right, bottom, fillPaint)
            }
            MotionCardStyle.NEON_GLASS_HOLO -> {
                // Iridescent dual holo discs + sweeping prismatic scan line
                fillPaint.color = Color.argb((animAlpha * 0.20f).toInt(), 236, 72, 153)
                canvas.drawCircle(cx - cardW * 0.12f, cy - cardH * 0.08f, cardW * 0.28f, fillPaint)
                fillPaint.color = Color.argb((animAlpha * 0.18f).toInt(), 6, 182, 212)
                canvas.drawCircle(cx + cardW * 0.12f, cy + cardH * 0.02f, cardW * 0.28f, fillPaint)
                val scanY = top + ((t * 0.72f) % 1f) * cardH
                strokePaint.color = Color.argb((animAlpha * 0.42f).toInt(), 56, 189, 248)
                strokePaint.strokeWidth = 2.5f
                canvas.drawLine(left, scanY, right, scanY, strokePaint)
            }
            else -> {
                // Soft upper radial highlight behind photo-card subject
                fillPaint.color = Color.argb((animAlpha * 0.14f).toInt(), 56, 189, 248)
                canvas.drawCircle(cx, cy - cardH * 0.07f, cardW * 0.30f, fillPaint)
            }
        }

        // Top mini editorial status header pill inside card
        val headerH = cardH * 0.145f
        val tagText = when {
            item.isNegated -> "FACT CHECK • FALSE / NO"
            item.cardSubtext.isNotBlank() -> item.cardSubtext.uppercase()
            item.motionCardStyle == MotionCardStyle.TACTICAL_HUD_CARD -> "INTEL VISUAL • LIVE"
            item.motionCardStyle == MotionCardStyle.EDITORIAL_FRAME -> "NEWS DESK • VISUAL"
            item.motionCardStyle == MotionCardStyle.ROAST_MEME_CARD -> "ROAST DESK • HOT TAKE"
            item.motionCardStyle == MotionCardStyle.COMIC_POP_CARD -> "COMEDY & MEME • POP"
            item.motionCardStyle == MotionCardStyle.DOC_CHRONICLE_CARD -> "DOC ARCHIVE • STORY"
            item.motionCardStyle == MotionCardStyle.CYBER_KINETIC_CARD -> "INFOGRAPHIC • DATA"
            item.motionCardStyle == MotionCardStyle.LUXURY_GOLD_CARD -> "PREMIUM EDITION • VIP"
            item.motionCardStyle == MotionCardStyle.NEON_GLASS_HOLO -> "HOLO PRISM • PRO"
            else -> "AUTO MOTION CARD"
        }
        fillPaint.color = Color.argb((animAlpha * 0.52f).toInt(), 6, 10, 18)
        canvas.drawRect(left, top, right, top + headerH, fillPaint)

        // Pulsing status dot on header left
        val dotPulse = 0.55f + 0.45f * abs(sin(t * 5.2f))
        fillPaint.color = applyColorAlpha(
            if (item.isNegated) Color.rgb(239, 68, 68) else rimColor,
            (animAlpha * dotPulse).toInt()
        )
        canvas.drawCircle(left + cardW * 0.085f, top + headerH * 0.52f, headerH * 0.22f, fillPaint)

        textPaint.typeface = monoFace
        textPaint.textSize = (headerH * 0.50f).coerceIn(9f, 24f)
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = Color.argb((animAlpha * 0.88f).toInt(), 226, 232, 240)
        canvas.drawText(
            tagText.take(26),
            left + cardW * 0.14f,
            top + headerH * 0.68f,
            textPaint
        )

        // Animated progress thin line at bottom of header showing beat progress
        val beatProg = (localMs / totalDur).coerceIn(0f, 1f)
        fillPaint.color = applyColorAlpha(rimColor, animAlpha)
        canvas.drawRect(left, top + headerH - 2.5f, left + cardW * beatProg, top + headerH, fillPaint)

        // Footer caption band inside card
        val footerText = item.calloutBadge.ifBlank { item.label }.trim()
        val hasFooter = footerText.isNotBlank()
        val footerH = if (hasFooter) cardH * 0.21f else 0f
        if (hasFooter) {
            fillPaint.color = Color.argb((animAlpha * 0.84f).toInt(), 8, 12, 22)
            canvas.drawRect(left, bottom - footerH, right, bottom, fillPaint)

            textPaint.typeface = headlineFace
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = (footerH * 0.46f).coerceIn(11f, 34f)
            val maxTxtW = cardW * 0.86f
            val measured = textPaint.measureText(footerText)
            if (measured > maxTxtW && measured > 1f) {
                textPaint.textSize *= (maxTxtW / measured)
            }
            textPaint.color = Color.argb(animAlpha, 255, 255, 255)
            canvas.drawText(footerText, cx, bottom - footerH * 0.34f, textPaint)
        }

        // Center animated subject visual (vector sticker or custom GIF)
        val visualAreaCenterY = top + headerH + ((cardH - headerH - footerH) * 0.50f)
        val visualSize = minOf(cardW * 0.56f, (cardH - headerH - footerH) * 0.84f)
        drawInnerVisual(cx, visualAreaCenterY, visualSize, localMs, animAlpha)

        canvas.restore()

        // Outer luminous rim border
        strokePaint.color = applyColorAlpha(rimColor, (animAlpha * 0.65f).toInt())
        strokePaint.strokeWidth = (cardW * 0.011f).coerceIn(1.6f, 4f)
        canvas.drawRoundRect(rectF, radius, radius, strokePaint)

        // Viewfinder / Photo-Frame corner brackets for GLASS_PHOTO_CARD, TACTICAL_HUD_CARD, CYBER_KINETIC_CARD, DOC_CHRONICLE_CARD, LUXURY_GOLD_CARD & NEON_GLASS_HOLO
        if (item.motionCardStyle == MotionCardStyle.GLASS_PHOTO_CARD ||
            item.motionCardStyle == MotionCardStyle.TACTICAL_HUD_CARD ||
            item.motionCardStyle == MotionCardStyle.CYBER_KINETIC_CARD ||
            item.motionCardStyle == MotionCardStyle.DOC_CHRONICLE_CARD ||
            item.motionCardStyle == MotionCardStyle.LUXURY_GOLD_CARD ||
            item.motionCardStyle == MotionCardStyle.NEON_GLASS_HOLO
        ) {
            val brLen = cardW * 0.085f
            val inset = cardW * 0.03f
            strokePaint.color = applyColorAlpha(
                if (item.isNegated) Color.rgb(239, 68, 68) else Color.rgb(250, 204, 21),
                animAlpha
            )
            strokePaint.strokeWidth = (cardW * 0.014f).coerceIn(2f, 4.5f)
            // Top-left bracket
            canvas.drawLine(left - inset, top + brLen, left - inset, top - inset, strokePaint)
            canvas.drawLine(left - inset, top - inset, left + brLen, top - inset, strokePaint)
            // Top-right bracket
            canvas.drawLine(right - brLen, top - inset, right + inset, top - inset, strokePaint)
            canvas.drawLine(right + inset, top - inset, right + inset, top + brLen, strokePaint)
            // Bottom-left bracket
            canvas.drawLine(left - inset, bottom - brLen, left - inset, bottom + inset, strokePaint)
            canvas.drawLine(left - inset, bottom + inset, left + brLen, bottom + inset, strokePaint)
            // Bottom-right bracket
            canvas.drawLine(right - brLen, bottom + inset, right + inset, bottom + inset, strokePaint)
            canvas.drawLine(right + inset, bottom - brLen, right + inset, bottom + inset, strokePaint)
        }

        // Semantic Negation Red X Stamp on top-right corner of the card when negated
        if (item.isNegated) {
            val rx = (right - cardW * 0.06f).coerceAtMost(w - minDim * 0.06f)
            val ry = (top + headerH + cardH * 0.07f).coerceAtLeast(minDim * 0.08f)
            val badgeR = (cardW * 0.095f).coerceIn(13f, minDim * 0.075f)
            fillPaint.color = Color.argb((animAlpha * 0.35f).toInt(), 239, 68, 68)
            canvas.drawCircle(rx, ry, badgeR * 1.35f, fillPaint)
            fillPaint.color = Color.argb(animAlpha, 220, 38, 38)
            canvas.drawCircle(rx, ry, badgeR, fillPaint)
            strokePaint.color = Color.argb(animAlpha, 255, 255, 255)
            strokePaint.strokeWidth = (badgeR * 0.24f).coerceAtLeast(2f)
            val arm = badgeR * 0.45f
            canvas.drawLine(rx - arm, ry - arm, rx + arm, ry + arm, strokePaint)
            canvas.drawLine(rx + arm, ry - arm, rx - arm, ry + arm, strokePaint)
        }

        canvas.restore()
    }

    private fun applyColorAlpha(color: Int, alpha: Int): Int {
        val a = (Color.alpha(color) * (alpha / 255f)).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
