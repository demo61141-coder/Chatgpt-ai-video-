package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import com.example.model.AnimatedStickerKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 12 Zero-Allocation Motion-Graphics Explainer & Documentary Infographic Vector Shapes
 * inspired by modern tutorial, tech/AI, SaaS, comparison, and informative reel aesthetics.
 */
object AnimatedStickerExplainerShapes {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val dashEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    private val path = Path()
    private val rectF = RectF()

    fun drawExplainer(
        c: Canvas,
        kind: AnimatedStickerKind,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        when (kind) {
            AnimatedStickerKind.BROWSER_SEARCH_BAR -> drawBrowserSearchBar(c, r, t, alpha, labelText, typeface)
            AnimatedStickerKind.QR_SCAN_CARD -> drawQrScanCard(c, r, t, alpha, labelText, typeface)
            AnimatedStickerKind.CHECKLIST_PILLS -> drawChecklistPills(c, r, t, alpha)
            AnimatedStickerKind.STEP_NUMBER_BADGE -> drawStepNumberBadge(c, r, t, alpha, labelText, typeface)
            AnimatedStickerKind.GRID_MATRIX_COUNTER -> drawGridMatrixCounter(c, r, t, alpha)
            AnimatedStickerKind.ORBIT_SATELLITE_BEAM -> drawOrbitSatelliteBeam(c, r, t, alpha)
            AnimatedStickerKind.SERVER_RACK_STREAM -> drawServerRackStream(c, r, t, alpha)
            AnimatedStickerKind.FILE_TRANSFER_LINK -> drawFileTransferLink(c, r, t, alpha)
            AnimatedStickerKind.IMAGE_RESIZE_FRAME -> drawImageResizeFrame(c, r, t, alpha)
            AnimatedStickerKind.VERIFY_APPROVAL_STAMP -> drawVerifyApprovalStamp(c, r, t, alpha, labelText, typeface)
            AnimatedStickerKind.PROS_COMPARISON_ROW -> drawProsComparisonRow(c, r, t, alpha, labelText, typeface)
            AnimatedStickerKind.FOLLOW_SUBSCRIBE_PILL -> drawFollowSubscribePill(c, r, t, alpha, labelText, typeface)
            else -> Unit
        }
    }

    private fun drawBrowserSearchBar(
        c: Canvas,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        // Glassmorphic browser window with traffic dots + animated URL search bar + cursor
        rectF.set(-r * 0.90f, -r * 0.62f, r * 0.90f, r * 0.58f)
        fillPaint.color = Color.argb((alpha * 0.94f).toInt(), 15, 23, 42)
        c.drawRoundRect(rectF, r * 0.16f, r * 0.16f, fillPaint)
        strokePaint.color = Color.argb(alpha, 56, 189, 248)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.16f, r * 0.16f, strokePaint)

        // Browser header bar
        rectF.set(-r * 0.90f, -r * 0.62f, r * 0.90f, -r * 0.36f)
        fillPaint.color = Color.argb(alpha, 30, 41, 59)
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, fillPaint)
        c.drawRect(-r * 0.90f, -r * 0.48f, r * 0.90f, -r * 0.36f, fillPaint)

        // Traffic dots
        fillPaint.color = Color.argb(alpha, 239, 68, 68)
        c.drawCircle(-r * 0.72f, -r * 0.49f, r * 0.055f, fillPaint)
        fillPaint.color = Color.argb(alpha, 250, 204, 21)
        c.drawCircle(-r * 0.58f, -r * 0.49f, r * 0.055f, fillPaint)
        fillPaint.color = Color.argb(alpha, 16, 185, 129)
        c.drawCircle(-r * 0.44f, -r * 0.49f, r * 0.055f, fillPaint)

        // Glowing white pill search bar
        rectF.set(-r * 0.76f, -r * 0.22f, r * 0.76f, r * 0.12f)
        fillPaint.color = Color.argb(alpha, 248, 250, 252)
        c.drawRoundRect(rectF, r * 0.17f, r * 0.17f, fillPaint)

        // Magnifying glass icon inside search pill
        strokePaint.color = Color.argb(alpha, 37, 99, 235)
        strokePaint.strokeWidth = r * 0.045f
        c.drawCircle(-r * 0.58f, -r * 0.06f, r * 0.075f, strokePaint)
        c.drawLine(-r * 0.53f, -r * 0.01f, -r * 0.46f, r * 0.06f, strokePaint)

        // Domain / query text with blinking typing cursor
        val query = labelText.ifBlank { "search.web" }.take(14)
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = (r * 0.19f).coerceAtLeast(9f)
        textPaint.color = Color.argb(alpha, 15, 23, 42)
        c.drawText(query, r * 0.06f, r * 0.02f, textPaint)

        if ((t * 3.0f).toInt() % 2 == 0) {
            fillPaint.color = Color.argb(alpha, 37, 99, 235)
            c.drawRect(r * 0.58f, -r * 0.15f, r * 0.62f, r * 0.05f, fillPaint)
        }

        // Animated result shimmer bars below search bar
        val barProg = (t * 1.4f) % 1f
        fillPaint.color = Color.argb((alpha * 0.55f).toInt(), 56, 189, 248)
        rectF.set(-r * 0.72f, r * 0.24f, -r * 0.72f + r * 1.44f * (0.4f + 0.6f * sin(barProg * PI).toFloat()), r * 0.34f)
        c.drawRoundRect(rectF, r * 0.05f, r * 0.05f, fillPaint)

        fillPaint.color = Color.argb((alpha * 0.35f).toInt(), 167, 139, 250)
        rectF.set(-r * 0.72f, r * 0.40f, r * 0.32f, r * 0.49f)
        c.drawRoundRect(rectF, r * 0.05f, r * 0.05f, fillPaint)
    }

    private fun drawQrScanCard(
        c: Canvas,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        // Digital Smart Card / Business Card with animated green laser QR scanner
        rectF.set(-r * 0.86f, -r * 0.56f, r * 0.86f, r * 0.56f)
        fillPaint.color = Color.argb(alpha, 17, 24, 39)
        c.drawRoundRect(rectF, r * 0.16f, r * 0.16f, fillPaint)
        strokePaint.color = Color.argb(alpha, 16, 185, 129)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.16f, r * 0.16f, strokePaint)

        // White QR plate on left
        rectF.set(-r * 0.72f, -r * 0.40f, -r * 0.02f, r * 0.30f)
        fillPaint.color = Color.argb(alpha, 255, 255, 255)
        c.drawRoundRect(rectF, r * 0.08f, r * 0.08f, fillPaint)

        // 3x3 crisp QR modules
        fillPaint.color = Color.argb(alpha, 15, 23, 42)
        val cell = r * 0.14f
        for (gx in 0..2) {
            for (gy in 0..2) {
                if ((gx + gy) % 2 == 0 || (gx == 0 && gy == 0) || (gx == 2 && gy == 0)) {
                    val left = -r * 0.62f + gx * (cell * 1.35f)
                    val top = -r * 0.30f + gy * (cell * 1.35f)
                    c.drawRect(left, top, left + cell, top + cell, fillPaint)
                }
            }
        }

        // Animated neon green laser scan beam sweeping down QR plate
        val scanOffset = -r * 0.36f + ((sin(t * 4.2f) * 0.5f + 0.5f) * r * 0.62f)
        strokePaint.color = Color.argb(alpha, 34, 197, 94)
        strokePaint.strokeWidth = r * 0.055f
        c.drawLine(-r * 0.75f, scanOffset, r * 0.01f, scanOffset, strokePaint)

        // Right-side digital contact lines & badge
        fillPaint.color = Color.argb(alpha, 56, 189, 248)
        rectF.set(r * 0.10f, -r * 0.34f, r * 0.72f, -r * 0.18f)
        c.drawRoundRect(rectF, r * 0.06f, r * 0.06f, fillPaint)
        fillPaint.color = Color.argb((alpha * 0.6f).toInt(), 203, 213, 225)
        rectF.set(r * 0.10f, -r * 0.08f, r * 0.64f, r * 0.02f)
        c.drawRoundRect(rectF, r * 0.04f, r * 0.04f, fillPaint)
        rectF.set(r * 0.10f, r * 0.10f, r * 0.54f, r * 0.20f)
        c.drawRoundRect(rectF, r * 0.04f, r * 0.04f, fillPaint)

        val tag = labelText.ifBlank { "SCAN QR" }.take(10)
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = (r * 0.16f).coerceAtLeast(8f)
        textPaint.color = Color.argb(alpha, 34, 197, 94)
        c.drawText(tag, r * 0.40f, r * 0.42f, textPaint)
    }

    private fun drawChecklistPills(c: Canvas, r: Float, t: Float, alpha: Int) {
        // 3 cascading rounded pill rows with animated green checkmarks (Canva/Explainer benefit bullets)
        val rowColors = intArrayOf(
            Color.argb(alpha, 16, 185, 129),
            Color.argb(alpha, 56, 189, 248),
            Color.argb(alpha, 245, 158, 11)
        )
        for (i in 0..2) {
            val phase = ((t * 1.8f) - i * 0.25f).coerceIn(0f, 100f)
            val slide = sin(minOf(phase, 1f) * PI * 0.5).toFloat()
            val yCenter = -r * 0.46f + i * r * 0.46f
            val xOff = (1f - slide) * r * 0.28f

            rectF.set(-r * 0.84f + xOff, yCenter - r * 0.16f, r * 0.84f + xOff, yCenter + r * 0.16f)
            fillPaint.color = Color.argb((alpha * 0.92f).toInt(), 20, 30, 50)
            c.drawRoundRect(rectF, r * 0.15f, r * 0.15f, fillPaint)
            strokePaint.color = rowColors[i]
            strokePaint.strokeWidth = r * 0.04f
            c.drawRoundRect(rectF, r * 0.15f, r * 0.15f, strokePaint)

            // Check badge circle
            fillPaint.color = rowColors[i]
            c.drawCircle(-r * 0.62f + xOff, yCenter, r * 0.11f, fillPaint)
            strokePaint.color = Color.argb(alpha, 12, 16, 24)
            strokePaint.strokeWidth = r * 0.045f
            c.drawLine(-r * 0.67f + xOff, yCenter, -r * 0.62f + xOff, yCenter + r * 0.05f, strokePaint)
            c.drawLine(-r * 0.62f + xOff, yCenter + r * 0.05f, -r * 0.55f + xOff, yCenter - r * 0.05f, strokePaint)

            // Highlight line inside row
            fillPaint.color = Color.argb((alpha * 0.85f).toInt(), 226, 232, 240)
            val barEnd = if (i == 1) r * 0.50f else r * 0.66f
            rectF.set(-r * 0.40f + xOff, yCenter - r * 0.05f, barEnd + xOff, yCenter + r * 0.05f)
            c.drawRoundRect(rectF, r * 0.04f, r * 0.04f, fillPaint)
        }
    }

    private fun drawStepNumberBadge(
        c: Canvas,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        // Rotating dashed tech ring + bright center counter circle ("01", "1/10", etc.)
        val pulse = 0.94f + 0.08f * abs(sin(t * 4.5f))
        c.save()
        c.rotate(t * 36f)
        strokePaint.pathEffect = dashEffect
        strokePaint.color = Color.argb(alpha, 56, 189, 248)
        strokePaint.strokeWidth = r * 0.08f
        c.drawCircle(0f, 0f, r * 0.84f, strokePaint)
        strokePaint.pathEffect = null
        c.restore()

        fillPaint.color = Color.argb(alpha, 37, 99, 235)
        c.drawCircle(0f, 0f, r * 0.66f * pulse, fillPaint)
        strokePaint.color = Color.argb(alpha, 250, 204, 21)
        strokePaint.strokeWidth = r * 0.06f
        c.drawCircle(0f, 0f, r * 0.66f * pulse, strokePaint)

        val numStr = Regex("""\d+""").find(labelText)?.value?.take(3)?.padStart(2, '0') ?: "01"
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = r * 0.56f
        textPaint.color = Color.argb(alpha, 255, 255, 255)
        c.drawText(numStr, 0f, r * 0.14f, textPaint)

        textPaint.textSize = (r * 0.20f).coerceAtLeast(8f)
        textPaint.color = Color.argb(alpha, 250, 204, 21)
        c.drawText("STEP", 0f, r * 0.42f, textPaint)
    }

    private fun drawGridMatrixCounter(c: Canvas, r: Float, t: Float, alpha: Int) {
        // GPU/Compute LED matrix grid like the SpaceX/Nvidia "72 GPUs" reference video!
        rectF.set(-r * 0.86f, -r * 0.70f, r * 0.86f, r * 0.70f)
        fillPaint.color = Color.argb((alpha * 0.94f).toInt(), 10, 18, 32)
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, fillPaint)
        strokePaint.color = Color.argb(alpha, 16, 185, 129)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, strokePaint)

        val cols = 6
        val rows = 4
        val activeLimit = (((t * 14f) % (cols * rows + 2))).toInt()
        val cellW = r * 0.20f
        val cellH = r * 0.20f
        val startX = -r * 0.70f
        val startY = -r * 0.50f
        var idx = 0
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val x = startX + col * (cellW * 1.22f)
                val y = startY + row * (cellH * 1.30f)
                val lit = idx <= activeLimit
                fillPaint.color = if (lit) {
                    if (idx % 5 == 0) Color.argb(alpha, 56, 189, 248) else Color.argb(alpha, 16, 185, 129)
                } else {
                    Color.argb((alpha * 0.35f).toInt(), 51, 65, 85)
                }
                rectF.set(x, y, x + cellW, y + cellH)
                c.drawRoundRect(rectF, r * 0.04f, r * 0.04f, fillPaint)
                idx++
            }
        }
    }

    private fun drawOrbitSatelliteBeam(c: Canvas, r: Float, t: Float, alpha: Int) {
        // Curved planetary horizon + orbiting satellite with dual solar panels + sun charging beam!
        strokePaint.color = Color.argb((alpha * 0.55f).toInt(), 56, 189, 248)
        strokePaint.strokeWidth = r * 0.045f
        rectF.set(-r * 1.1f, r * 0.26f, r * 1.1f, r * 1.35f)
        c.drawArc(rectF, 200f, 140f, false, strokePaint)

        // Glowing sun orb in top-left emitting solar power beam
        val glow = 0.85f + 0.15f * sin(t * 4f)
        fillPaint.color = Color.argb((alpha * 0.26f).toInt(), 250, 204, 21)
        c.drawCircle(-r * 0.62f, -r * 0.56f, r * 0.26f * glow, fillPaint)
        fillPaint.color = Color.argb(alpha, 250, 204, 21)
        c.drawCircle(-r * 0.62f, -r * 0.56f, r * 0.14f, fillPaint)

        // Solar charging beam from sun to satellite
        strokePaint.color = Color.argb((alpha * 0.72f).toInt(), 250, 204, 21)
        strokePaint.strokeWidth = r * 0.04f
        c.drawLine(-r * 0.48f, -r * 0.44f, r * 0.08f, -r * 0.06f, strokePaint)

        // Orbiting satellite body + blue solar wings
        val bobY = sin(t * 2.8f) * r * 0.07f
        c.save()
        c.translate(r * 0.14f, -r * 0.06f + bobY)
        c.rotate(-18f)

        // Solar panels
        fillPaint.color = Color.argb(alpha, 37, 99, 235)
        rectF.set(-r * 0.64f, -r * 0.14f, -r * 0.16f, r * 0.14f)
        c.drawRoundRect(rectF, r * 0.04f, r * 0.04f, fillPaint)
        rectF.set(r * 0.16f, -r * 0.14f, r * 0.64f, r * 0.14f)
        c.drawRoundRect(rectF, r * 0.04f, r * 0.04f, fillPaint)

        // Satellite core
        fillPaint.color = Color.argb(alpha, 226, 232, 240)
        rectF.set(-r * 0.18f, -r * 0.18f, r * 0.18f, r * 0.18f)
        c.drawRoundRect(rectF, r * 0.06f, r * 0.06f, fillPaint)
        fillPaint.color = Color.argb(alpha, 16, 185, 129)
        c.drawCircle(0f, 0f, r * 0.06f, fillPaint)
        c.restore()

        // Downlink laser beam to planet arc
        strokePaint.color = Color.argb(alpha, 6, 182, 212)
        strokePaint.strokeWidth = r * 0.045f
        c.drawLine(r * 0.14f, r * 0.10f + bobY, r * 0.14f, r * 0.56f, strokePaint)
    }

    private fun drawServerRackStream(c: Canvas, r: Float, t: Float, alpha: Int) {
        // Dual data-center server blades + animated fiber packet stream
        rectF.set(-r * 0.66f, -r * 0.78f, r * 0.66f, r * 0.78f)
        fillPaint.color = Color.argb(alpha, 15, 23, 42)
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, fillPaint)
        strokePaint.color = Color.argb(alpha, 56, 189, 248)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, strokePaint)

        for (blade in 0..3) {
            val yTop = -r * 0.62f + blade * r * 0.34f
            rectF.set(-r * 0.52f, yTop, r * 0.52f, yTop + r * 0.24f)
            fillPaint.color = Color.argb(alpha, 30, 41, 59)
            c.drawRoundRect(rectF, r * 0.06f, r * 0.06f, fillPaint)

            // Blinking activity LEDs
            val active = ((t * 5f).toInt() + blade) % 2 == 0
            fillPaint.color = if (active) Color.argb(alpha, 34, 197, 94) else Color.argb(alpha, 56, 189, 248)
            c.drawCircle(-r * 0.38f, yTop + r * 0.12f, r * 0.05f, fillPaint)
            fillPaint.color = Color.argb(alpha, 250, 204, 21)
            c.drawCircle(-r * 0.24f, yTop + r * 0.12f, r * 0.04f, fillPaint)

            // Moving data bar inside rack slot
            val flow = ((t * 1.6f + blade * 0.28f) % 1f)
            fillPaint.color = Color.argb((alpha * 0.75f).toInt(), 56, 189, 248)
            rectF.set(-r * 0.06f, yTop + r * 0.08f, -r * 0.06f + r * 0.48f * flow, yTop + r * 0.16f)
            c.drawRoundRect(rectF, r * 0.03f, r * 0.03f, fillPaint)
        }
    }

    private fun drawFileTransferLink(c: Canvas, r: Float, t: Float, alpha: Int) {
        // Phone <-> Laptop wireless transfer with flying glowing file packet (like PairDrop)
        // Left Smartphone
        rectF.set(-r * 0.86f, -r * 0.46f, -r * 0.36f, r * 0.46f)
        fillPaint.color = Color.argb(alpha, 30, 41, 59)
        c.drawRoundRect(rectF, r * 0.10f, r * 0.10f, fillPaint)
        strokePaint.color = Color.argb(alpha, 56, 189, 248)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.10f, r * 0.10f, strokePaint)

        // Right Laptop/Monitor
        rectF.set(r * 0.22f, -r * 0.36f, r * 0.88f, r * 0.26f)
        fillPaint.color = Color.argb(alpha, 30, 41, 59)
        c.drawRoundRect(rectF, r * 0.08f, r * 0.08f, fillPaint)
        strokePaint.color = Color.argb(alpha, 16, 185, 129)
        c.drawRoundRect(rectF, r * 0.08f, r * 0.08f, strokePaint)
        fillPaint.color = Color.argb(alpha, 148, 163, 184)
        c.drawRect(r * 0.14f, r * 0.28f, r * 0.94f, r * 0.38f, fillPaint)

        // Dotted transfer arc
        strokePaint.pathEffect = dashEffect
        strokePaint.color = Color.argb((alpha * 0.65f).toInt(), 250, 204, 21)
        strokePaint.strokeWidth = r * 0.04f
        path.reset()
        path.moveTo(-r * 0.34f, -r * 0.08f)
        path.quadTo(-r * 0.05f, -r * 0.52f, r * 0.22f, -r * 0.08f)
        c.drawPath(path, strokePaint)
        strokePaint.pathEffect = null

        // Moving packet dot along arc
        val prog = (t * 1.4f) % 1f
        val px = -r * 0.34f + prog * r * 0.56f
        val py = -r * 0.08f - sin(prog * PI).toFloat() * r * 0.24f
        fillPaint.color = Color.argb(alpha, 34, 197, 94)
        c.drawCircle(px, py, r * 0.11f, fillPaint)
    }

    private fun drawImageResizeFrame(c: Canvas, r: Float, t: Float, alpha: Int) {
        // Animated crop/resize bounding box with pulsing corner handles + landscape photo inside
        val morph = 0.72f + 0.22f * abs(sin(t * 2.2f))
        val hw = r * 0.78f * morph
        val hh = r * 0.60f

        rectF.set(-hw, -hh, hw, hh)
        fillPaint.color = Color.argb(alpha, 24, 34, 58)
        c.drawRoundRect(rectF, r * 0.08f, r * 0.08f, fillPaint)

        // Sun & hills inside frame
        fillPaint.color = Color.argb(alpha, 250, 204, 21)
        c.drawCircle(-hw * 0.45f, -hh * 0.35f, r * 0.11f, fillPaint)
        path.reset()
        path.moveTo(-hw * 0.85f, hh * 0.75f)
        path.lineTo(-hw * 0.15f, -hh * 0.10f)
        path.lineTo(hw * 0.30f, hh * 0.45f)
        path.lineTo(hw * 0.65f, hh * 0.05f)
        path.lineTo(hw * 0.85f, hh * 0.75f)
        path.close()
        fillPaint.color = Color.argb(alpha, 56, 189, 248)
        c.drawPath(path, fillPaint)

        // Dashed crop outline + 4 glowing corner anchor squares
        strokePaint.color = Color.argb(alpha, 250, 204, 21)
        strokePaint.strokeWidth = r * 0.05f
        c.drawRect(rectF, strokePaint)

        fillPaint.color = Color.argb(alpha, 255, 255, 255)
        val hs = r * 0.09f
        c.drawRect(-hw - hs, -hh - hs, -hw + hs, -hh + hs, fillPaint)
        c.drawRect(hw - hs, -hh - hs, hw + hs, -hh + hs, fillPaint)
        c.drawRect(-hw - hs, hh - hs, -hw + hs, hh + hs, fillPaint)
        c.drawRect(hw - hs, hh - hs, hw + hs, hh + hs, fillPaint)
    }

    private fun drawVerifyApprovalStamp(
        c: Canvas,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        // Shield / document badge with popping green verified checkmark (FCC/PDF/Approved)
        val scale = 0.92f + 0.08f * sin(t * 5f)
        c.save()
        c.scale(scale, scale)

        fillPaint.color = Color.argb(alpha, 16, 185, 129)
        c.drawCircle(0f, -r * 0.06f, r * 0.66f, fillPaint)
        strokePaint.color = Color.argb(alpha, 167, 243, 208)
        strokePaint.strokeWidth = r * 0.06f
        c.drawCircle(0f, -r * 0.06f, r * 0.74f, strokePaint)

        // Crisp white checkmark
        strokePaint.color = Color.argb(alpha, 255, 255, 255)
        strokePaint.strokeWidth = r * 0.14f
        c.drawLine(-r * 0.30f, -r * 0.06f, -r * 0.06f, r * 0.18f, strokePaint)
        c.drawLine(-r * 0.06f, r * 0.18f, r * 0.34f, -r * 0.28f, strokePaint)

        val tag = labelText.ifBlank { "APPROVED" }.take(10)
        rectF.set(-r * 0.62f, r * 0.48f, r * 0.62f, r * 0.82f)
        fillPaint.color = Color.argb(alpha, 15, 23, 42)
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, fillPaint)
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = (r * 0.21f).coerceAtLeast(9f)
        textPaint.color = Color.argb(alpha, 167, 243, 208)
        c.drawText(tag, 0f, r * 0.72f, textPaint)
        c.restore()
    }

    private fun drawProsComparisonRow(
        c: Canvas,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        // Split Myth (Red X) vs Reality/Fact (Green Check) comparison panel
        val pulse = 0.94f + 0.06f * sin(t * 4f)
        // Left Red card
        rectF.set(-r * 0.92f, -r * 0.46f, -r * 0.08f, r * 0.46f)
        fillPaint.color = Color.argb((alpha * 0.92f).toInt(), 69, 10, 20)
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, fillPaint)
        strokePaint.color = Color.argb(alpha, 239, 68, 68)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, strokePaint)
        strokePaint.strokeWidth = r * 0.10f
        c.drawLine(-r * 0.64f, -r * 0.14f, -r * 0.36f, r * 0.14f, strokePaint)
        c.drawLine(-r * 0.36f, -r * 0.14f, -r * 0.64f, r * 0.14f, strokePaint)

        // Right Green card
        rectF.set(r * 0.08f, -r * 0.46f, r * 0.92f, r * 0.46f)
        fillPaint.color = Color.argb((alpha * 0.92f).toInt(), 6, 48, 36)
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, fillPaint)
        strokePaint.color = Color.argb(alpha, 16, 185, 129)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.14f, r * 0.14f, strokePaint)
        strokePaint.strokeWidth = r * 0.10f
        c.drawLine(r * 0.34f, 0f, r * 0.48f, r * 0.16f, strokePaint)
        c.drawLine(r * 0.48f, r * 0.16f, r * 0.68f, -r * 0.16f, strokePaint)

        // Center VS pill
        fillPaint.color = Color.argb(alpha, 250, 204, 21)
        c.drawCircle(0f, 0f, r * 0.22f * pulse, fillPaint)
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = (r * 0.20f).coerceAtLeast(8f)
        textPaint.color = Color.argb(alpha, 15, 23, 42)
        c.drawText("VS", 0f, r * 0.07f, textPaint)
    }

    private fun drawFollowSubscribePill(
        c: Canvas,
        r: Float,
        t: Float,
        alpha: Int,
        labelText: String,
        typeface: Typeface?
    ) {
        // Glowing Save / Bookmark / Follow pill with animated cursor click
        val bounce = 0.95f + 0.06f * abs(sin(t * 5f))
        c.save()
        c.scale(bounce, bounce)

        rectF.set(-r * 0.88f, -r * 0.34f, r * 0.88f, r * 0.34f)
        fillPaint.color = Color.argb(alpha, 225, 29, 72)
        c.drawRoundRect(rectF, r * 0.32f, r * 0.32f, fillPaint)
        strokePaint.color = Color.argb(alpha, 250, 204, 21)
        strokePaint.strokeWidth = r * 0.045f
        c.drawRoundRect(rectF, r * 0.32f, r * 0.32f, strokePaint)

        // Bookmark icon on left
        path.reset()
        path.moveTo(-r * 0.66f, -r * 0.18f)
        path.lineTo(-r * 0.46f, -r * 0.18f)
        path.lineTo(-r * 0.46f, r * 0.18f)
        path.lineTo(-r * 0.56f, r * 0.08f)
        path.lineTo(-r * 0.66f, r * 0.18f)
        path.close()
        fillPaint.color = Color.argb(alpha, 255, 255, 255)
        c.drawPath(path, fillPaint)

        val cta = labelText.ifBlank { "SAVE & FOLLOW" }.take(13)
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = (r * 0.24f).coerceAtLeast(10f)
        textPaint.color = Color.argb(alpha, 255, 255, 255)
        c.drawText(cta, r * 0.14f, r * 0.08f, textPaint)
        c.restore()
    }
}
