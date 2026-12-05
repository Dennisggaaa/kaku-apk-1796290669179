package com.example.vicecity

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.*

object TextureAtlasGenerator {
    fun createRadarTexture(size: Int = 256): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(49, 66, 54))
        var seed = 713
        repeat(1800) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val x = (seed % size).toFloat()
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val y = (seed % size).toFloat()
            val shade = 48 + (seed % 28)
            paint.color = Color.argb(90, shade, shade + 12, shade - 8)
            canvas.drawCircle(x, y, 0.7f + (seed % 10) / 10f, paint)
        }
        val step = size / 4f
        paint.color = Color.rgb(112, 116, 104)
        paint.strokeWidth = size * 0.075f
        for (i in 0..4) {
            val pos = i * step
            canvas.drawLine(pos, 0f, pos, size.toFloat(), paint)
            canvas.drawLine(0f, pos, size.toFloat(), pos, paint)
        }
        paint.color = Color.rgb(53, 58, 57)
        paint.strokeWidth = size * 0.055f
        for (i in 0..4) {
            val pos = i * step
            canvas.drawLine(pos, 0f, pos, size.toFloat(), paint)
            canvas.drawLine(0f, pos, size.toFloat(), pos, paint)
        }
        paint.color = Color.rgb(216, 183, 115)
        paint.strokeWidth = 2f
        paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(8f, 9f), 0f)
        for (i in 0..4) {
            val pos = i * step
            canvas.drawLine(pos, 0f, pos, size.toFloat(), paint)
            canvas.drawLine(0f, pos, size.toFloat(), pos, paint)
        }
        paint.pathEffect = null
        return bitmap
    }

    fun createAsphalt(size: Int = 512): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(39, 43, 45))
        var seed = 19
        repeat(size * 7) {
            seed = (seed * 1664525 + 1013904223) and 0x7fffffff
            val x = (seed % size).toFloat()
            seed = (seed * 1664525 + 1013904223) and 0x7fffffff
            val y = (seed % size).toFloat()
            val c = 36 + seed % 28
            paint.color = Color.argb(120, c, c + 2, c + 3)
            canvas.drawCircle(x, y, 0.5f + seed % 3, paint)
        }
        paint.color = Color.rgb(219, 190, 128)
        paint.strokeWidth = 5f
        paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(36f, 28f), 0f)
        canvas.drawLine(size / 2f, 0f, size / 2f, size.toFloat(), paint)
        return bitmap
    }

    fun createFacade(size: Int = 512): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(155, 119, 87))
        val cell = size / 8f
        for (row in 0..7) for (col in 0..7) {
            val left = col * cell + 7f
            val top = row * cell + 7f
            paint.color = if ((row + col) % 3 == 0) Color.rgb(47, 76, 89) else Color.rgb(37, 59, 72)
            canvas.drawRoundRect(RectF(left, top, left + cell - 14f, top + cell - 14f), 3f, 3f, paint)
            paint.color = Color.argb(120, 239, 198, 130)
            paint.strokeWidth = 3f
            canvas.drawLine(left + 5f, top + cell - 20f, left + cell - 19f, top + cell - 20f, paint)
        }
        return bitmap
    }

    fun createGrass(size: Int = 256): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(43, 91, 48))
        var seed = 29
        repeat(2600) {
            seed = (seed * 1664525 + 1013904223) and 0x7fffffff
            val x = (seed % size).toFloat()
            seed = (seed * 1664525 + 1013904223) and 0x7fffffff
            val y = (seed % size).toFloat()
            paint.color = if (seed % 2 == 0) Color.rgb(57, 113, 55) else Color.rgb(31, 76, 42)
            paint.strokeWidth = 1f
            canvas.drawLine(x, y, x + (seed % 5), y - 2f - seed % 5, paint)
        }
        return bitmap
    }
}
