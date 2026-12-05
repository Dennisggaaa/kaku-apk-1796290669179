package com.example.vicecity

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.*

class HudOverlayView(context: Context, private val simulation: SandboxSimulation) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds = RectF()
    private val radarClip = Path()

    init {
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        isClickable = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        drawRadar(canvas, 92f, h - 96f)
        drawStatus(canvas, w - 24f, 24f)
        drawCrosshair(canvas, w * 0.5f, h * 0.48f)
    }

    private fun drawRadar(canvas: Canvas, cx: Float, cy: Float) {
        p.color = 0xD910171D.toInt()
        canvas.drawCircle(cx, cy, 72f, p)
        p.color = 0xFFB6C1B8.toInt()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        canvas.drawCircle(cx, cy, 68f, p)
        p.style = Paint.Style.FILL
        canvas.save()
        radarClip.reset()
        radarClip.addCircle(cx, cy, 63f, Path.Direction.CW)
        canvas.clipPath(radarClip)
        p.color = 0xFF39473E.toInt()
        canvas.drawRect(cx - 64f, cy - 64f, cx + 64f, cy + 64f, p)
        p.color = 0xFF7D8278.toInt()
        p.strokeWidth = 7f
        for (i in -3..3) {
            val off = i * 26f
            canvas.drawLine(cx + off, cy - 70f, cx + off, cy + 70f, p)
            canvas.drawLine(cx - 70f, cy + off, cx + 70f, cy + off, p)
        }
        p.color = 0xFFFFD47A.toInt()
        canvas.drawCircle(cx, cy, 3.5f, p)
        p.color = 0xFF62D8E7.toInt()
        simulation.traffic.forEach {
            val dx = (it.x - simulation.playerX) * 1.2f
            val dz = (it.z - simulation.playerZ) * 1.2f
            if (abs(dx) < 59f && abs(dz) < 59f) canvas.drawCircle(cx + dx, cy + dz, 2.4f, p)
        }
        p.color = 0xFFFF4E43.toInt()
        simulation.police.forEach {
            val dx = (it.x - simulation.playerX) * 1.2f
            val dz = (it.z - simulation.playerZ) * 1.2f
            if (abs(dx) < 59f && abs(dz) < 59f) canvas.drawCircle(cx + dx, cy + dz, 3.3f, p)
        }
        p.color = Color.WHITE
        val heading = Path().apply {
            moveTo(cx, cy - 11f)
            lineTo(cx - 5f, cy + 5f)
            lineTo(cx, cy + 2f)
            lineTo(cx + 5f, cy + 5f)
            close()
        }
        canvas.drawPath(heading, p)
        canvas.restore()
        p.color = 0xFFE5E1D4.toInt()
        p.textSize = 10f
        p.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        canvas.drawText("N", cx - 3f, cy - 78f, p)
    }

    private fun drawStatus(canvas: Canvas, right: Float, top: Float) {
        val left = right - 244f
        p.color = 0xC9151B20.toInt()
        canvas.drawRoundRect(left, top, right, top + 124f, 12f, 12f, p)
        p.color = 0xFFFFE2A4.toInt()
        p.textSize = 20f
        p.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        p.textAlign = Paint.Align.RIGHT
        canvas.drawText(simulation.timeText(), right - 14f, top + 25f, p)
        p.textSize = 15f
        p.color = 0xFF83E08A.toInt()
        canvas.drawText("\$" + String.format("%08d", simulation.money), right - 14f, top + 48f, p)
        p.textAlign = Paint.Align.LEFT
        drawBar(canvas, left + 14f, top + 61f, 210f, 10f, simulation.health / 100f, 0xFFE94A43.toInt())
        drawBar(canvas, left + 14f, top + 78f, 210f, 8f, simulation.armor / 100f, 0xFFE6E9E8.toInt())
        p.textSize = 17f
        p.color = 0xFFFFD56A.toInt()
        val stars = (1..5).joinToString(" ") { if (it <= simulation.wantedLevel) "★" else "☆" }
        canvas.drawText(stars, left + 12f, top + 111f, p)
        p.textAlign = Paint.Align.RIGHT
        p.textSize = 12f
        p.color = Color.WHITE
        canvas.drawText(simulation.weapon.name, right - 14f, top + 111f, p)
        p.textAlign = Paint.Align.LEFT
    }

    private fun drawBar(canvas: Canvas, x: Float, y: Float, width: Float, height: Float, value: Float, color: Int) {
        p.color = 0xFF252B2D.toInt()
        canvas.drawRoundRect(x, y, x + width, y + height, height / 2f, height / 2f, p)
        p.color = color
        canvas.drawRoundRect(x, y, x + width * value.coerceIn(0f, 1f), y + height, height / 2f, height / 2f, p)
    }

    private fun drawCrosshair(canvas: Canvas, cx: Float, cy: Float) {
        p.color = 0xCCFFFFFF.toInt()
        p.strokeWidth = 1.5f
        canvas.drawLine(cx - 7f, cy, cx - 2f, cy, p)
        canvas.drawLine(cx + 2f, cy, cx + 7f, cy, p)
        canvas.drawLine(cx, cy - 7f, cx, cy - 2f, p)
        canvas.drawLine(cx, cy + 2f, cx, cy + 7f, p)
    }
}
