package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.sin

/**
 * Lightweight hand-drawn flat 2D documentary scene layer.
 * Uses vector primitives only: no external bitmaps, so it stays fast on low-memory phones.
 */
object Flat2DSceneRenderer {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    fun draw(canvas: Canvas, w: Int, h: Int, theme: String, progress: Float, localMs: Long, alpha: Int) {
        val key = theme.uppercase()
        val dark = listOf("RADAR", "TACTICAL", "SPACE", "NIGHT", "CYBER", "MILITARY", "BORDER", "AIR", "DRONE")
            .any { key.contains(it) }
        val t = localMs / 1000f
        val a = alpha.coerceIn(0, 255)

        fill.color = if (dark) Color.argb(a, 10, 20, 35) else Color.argb(a, 248, 243, 226)
        canvas.drawColor(fill.color)
        if (dark) {
            // soft stars and a faint moving radar sweep
            for (i in 0..34) {
                val x = ((i * 73) % w).toFloat()
                val y = ((i * 137) % h).toFloat()
                fill.color = Color.argb((a * (0.25f + 0.2f * sin(t + i))).toInt().coerceIn(0, a), 220, 235, 245)
                canvas.drawCircle(x, y, if (i % 5 == 0) 2.4f else 1.2f, fill)
            }
            stroke.color = Color.argb((a * 0.16f).toInt(), 65, 190, 205)
            stroke.strokeWidth = 2f
            val cx = w * 0.5f; val cy = h * 0.40f
            canvas.drawCircle(cx, cy, w * 0.23f, stroke)
            canvas.drawCircle(cx, cy, w * 0.36f, stroke)
            val ang = t * 0.55f
            canvas.drawLine(cx, cy, cx + kotlin.math.cos(ang) * w * 0.34f, cy + kotlin.math.sin(ang) * w * 0.34f, stroke)
        } else {
            // warm paper-like backdrop, soft clouds and rolling hills
            fill.color = Color.argb((a * 0.55f).toInt(), 255, 255, 255)
            for (i in 0..4) {
                val x = ((i * w / 4f + t * 7f) % (w + 90f)) - 45f
                val y = h * (0.16f + (i % 2) * 0.07f)
                canvas.drawCircle(x, y, w * 0.045f, fill)
                canvas.drawCircle(x + w * 0.04f, y - 5f, w * 0.055f, fill)
                canvas.drawCircle(x + w * 0.08f, y, w * 0.04f, fill)
            }
            path.reset()
            path.moveTo(0f, h * 0.62f)
            path.quadTo(w * 0.22f, h * 0.43f, w * 0.45f, h * 0.62f)
            path.quadTo(w * 0.72f, h * 0.42f, w.toFloat(), h * 0.60f)
            path.lineTo(w.toFloat(), h.toFloat()); path.lineTo(0f, h.toFloat()); path.close()
            fill.color = Color.argb(a, 185, 211, 174); canvas.drawPath(path, fill)
            fill.color = Color.argb(a, 226, 215, 185)
            canvas.drawRect(0f, h * 0.78f, w.toFloat(), h.toFloat(), fill)
        }

        when {
            key.contains("MAP") || key.contains("BORDER") || key.contains("TACTICAL") -> drawMap(canvas, w, h, t, a)
            key.contains("AIR") || key.contains("DRONE") || key.contains("SPACE") || key.contains("RADAR") -> drawAircraft(canvas, w, h, t, a)
            key.contains("BUSINESS") || key.contains("STOCK") || key.contains("TECH") || key.contains("CYBER") -> drawBusiness(canvas, w, h, t, a)
            key.contains("MEDICAL") || key.contains("RESCUE") -> drawMedical(canvas, w, h, t, a)
            key.contains("SPORT") || key.contains("EDU") || key.contains("INFO") -> drawLearning(canvas, w, h, t, a)
            key.contains("VILLAGE") || key.contains("HILLS") || key.contains("NATURE") -> drawVillage(canvas, w, h, t, a)
            else -> drawPeopleScene(canvas, w, h, t, a)
        }
    }

    private fun drawMap(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        val cx = w * .5f; val cy = h * .43f; val r = w * .25f
        path.reset(); path.moveTo(cx-r*.55f,cy-r*.85f); path.lineTo(cx+r*.2f,cy-r*.75f)
        path.lineTo(cx+r*.75f,cy-r*.15f); path.lineTo(cx+r*.45f,cy+r*.8f)
        path.lineTo(cx-r*.15f,cy+r*.95f); path.lineTo(cx-r*.7f,cy+r*.25f); path.close()
        fill.color=Color.argb(a,65,145,105); canvas.drawPath(path,fill)
        stroke.color=Color.argb(a,250,210,90); stroke.strokeWidth=3f; canvas.drawPath(path,stroke)
        for(i in 0..2){ val x=cx-r*.45f+i*r*.42f; val y=cy+r*(.35f-i*.42f)
            fill.color=Color.argb((a*(.45f+.45f* kotlin.math.abs(sin(t*3+i)))).toInt(),230,65,65)
            canvas.drawCircle(x,y,8f,fill); stroke.color=Color.argb(a,255,235,200); stroke.strokeWidth=2f; canvas.drawCircle(x,y,14f,stroke)
        }
        // dotted route
        stroke.color=Color.argb(a,255,210,70); stroke.strokeWidth=3f
        for(i in 0..8){ val f=i/8f; canvas.drawCircle(cx-r*.48f+f*r*.95f,cy+r*.42f-f*r*.82f,2.5f,stroke) }
    }

    private fun drawAircraft(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        val x = w*(.18f + ((t*.10f)% .68f)); val y=h*.36f+sin(t*2f)*h*.025f
        stroke.color=Color.argb((a*.5f).toInt(),110,205,220); stroke.strokeWidth=2f
        c.drawLine(w*.08f,y+h*.12f,w*.92f,y+h*.12f,stroke)
        fill.color=Color.argb(a,225,232,232)
        path.reset(); path.moveTo(x+w*.12f,y); path.lineTo(x-w*.09f,y-h*.035f); path.lineTo(x-w*.02f,y)
        path.lineTo(x-w*.09f,y+h*.035f); path.close(); c.drawPath(path,fill)
        fill.color=Color.argb(a,239,85,75); c.drawCircle(x+w*.10f,y,3.5f,fill)
        for(i in 0..2){ stroke.color=Color.argb((a*.65f).toInt(),90,190,205); stroke.strokeWidth=2f
            c.drawCircle(w*(.25f+i*.25f),h*.62f, w*.055f,stroke) }
    }

    private fun drawBusiness(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        for(i in 0..3){ val bw=w*.14f; val x=w*(.12f+i*.20f); val bh=h*(.16f+(i%2)*.10f)
            fill.color=Color.argb(a,53,91,119); rect.set(x,h*.72f-bh,x+bw,h*.72f); c.drawRoundRect(rect,5f,5f,fill)
            fill.color=Color.argb(a,245,205,105)
            for(row in 0..2) for(col in 0..1) c.drawRect(x+bw*.2f+col*bw*.38f,h*.72f-bh*.82f+row*bh*.22f,x+bw*.3f+col*bw*.38f,h*.72f-bh*.72f+row*bh*.22f,fill)
        }
        stroke.color=Color.argb(a,90,190,140); stroke.strokeWidth=4f
        val p= (t*.12f)%1f; c.drawLine(w*.18f,h*.48f,w*(.18f+p*.6f),h*(.48f-p*.18f),stroke)
    }

    private fun drawMedical(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        fill.color=Color.argb(a,245,250,248); rect.set(w*.28f,h*.28f,w*.72f,h*.72f); c.drawRoundRect(rect,18f,18f,fill)
        fill.color=Color.argb(a,45,165,135); c.drawRect(w*.46f,h*.36f,w*.54f,h*.64f,fill); c.drawRect(w*.38f,h*.46f,w*.62f,h*.54f,fill)
        drawPerson(c,w*.22f,h*.68f,.72f,t,a,Color.rgb(64,118,154))
    }

    private fun drawLearning(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        fill.color=Color.argb(a,248,250,245); rect.set(w*.18f,h*.25f,w*.82f,h*.68f); c.drawRoundRect(rect,12f,12f,fill)
        fill.color=Color.argb(a,54,100,91); c.drawRect(w*.22f,h*.29f,w*.78f,h*.64f,fill)
        stroke.color=Color.argb(a,250,205,90); stroke.strokeWidth=5f
        c.drawLine(w*.32f,h*.42f,w*.68f,h*.42f,stroke); c.drawLine(w*.32f,h*.50f,w*.58f,h*.50f,stroke)
        drawPerson(c,w*.13f,h*.72f,.58f,t,a,Color.rgb(220,145,75))
    }

    private fun drawVillage(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        for(i in 0..2){ val x=w*(.15f+i*.29f); fill.color=Color.argb(a,171,116,76)
            path.reset(); path.moveTo(x,h*.60f); path.lineTo(x+w*.10f,h*.49f); path.lineTo(x+w*.20f,h*.60f); path.close(); c.drawPath(path,fill)
            fill.color=Color.argb(a,232,207,160); c.drawRect(x+w*.02f,h*.60f,x+w*.18f,h*.76f,fill)
        }
        drawPerson(c,w*.72f,h*.72f,.75f,t,a,Color.rgb(48,117,83))
    }

    private fun drawPeopleScene(c: Canvas, w: Int, h: Int, t: Float, a: Int) {
        drawPerson(c,w*.34f,h*.72f,.85f,t,a,Color.rgb(48,113,78))
        drawPerson(c,w*.66f,h*.72f,.85f,t+1f,a,Color.rgb(60,112,160))
    }

    private fun drawPerson(c: Canvas, x: Float, ground: Float, scale: Float, t: Float, a: Int, shirt: Int) {
        val bob=sin(t*3f)*3f*scale
        fill.color=Color.argb(a,218,164,119); c.drawCircle(x,ground-68f*scale+bob,17f*scale,fill)
        fill.color=Color.argb(a,42,49,52); rect.set(x-17f*scale,ground-88f*scale+bob,x+17f*scale,ground-76f*scale+bob); c.drawRoundRect(rect,8f,8f,fill)
        fill.color=Color.argb(a,Color.red(shirt),Color.green(shirt),Color.blue(shirt))
        rect.set(x-19f*scale,ground-49f*scale+bob,x+19f*scale,ground-10f*scale+bob); c.drawRoundRect(rect,8f,8f,fill)
        stroke.color=Color.argb(a,42,49,52); stroke.strokeWidth=5f*scale
        c.drawLine(x-8f*scale,ground-10f*scale+bob,x-13f*scale,ground+bob,stroke)
        c.drawLine(x+8f*scale,ground-10f*scale+bob,x+13f*scale,ground+bob,stroke)
        c.drawLine(x-18f*scale,ground-42f*scale+bob,x-34f*scale,ground-23f*scale+bob,stroke)
        c.drawLine(x+18f*scale,ground-42f*scale+bob,x+34f*scale,ground-26f*scale+bob,stroke)
    }
}
