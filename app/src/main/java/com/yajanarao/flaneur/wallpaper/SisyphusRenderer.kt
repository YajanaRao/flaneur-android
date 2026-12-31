package com.yajanarao.flaneur.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.yajanarao.flaneur.core.FlaneurTheme
import com.yajanarao.flaneur.core.SisyphusMoment
import com.yajanarao.flaneur.core.SisyphusPose
import com.yajanarao.flaneur.core.placeFrame

class SisyphusRenderer(
    private val assets: SisyphusAssets,
) {
    private val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val hillDest = Rect()
    private val spriteDest = RectF()
    private val hillSrc = Rect()

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        moment: SisyphusMoment,
        walkFrame: Int,
        theme: FlaneurTheme,
    ) {
        if (width <= 0 || height <= 0) return
        drawSky(canvas, width, height, moment)
        val ink = theme.palette.text.toInt()
        spritePaint.colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
        hillSrc.set(0, 0, assets.hill.width, assets.hill.height)
        hillDest.set(0, 0, width, height)
        canvas.drawBitmap(assets.hill, hillSrc, hillDest, spritePaint)
        val sprite = spriteFor(moment.pose, walkFrame)
        val placed = assets.path.placeFrame(moment.progress, width.toFloat(), height.toFloat())
        spriteDest.set(placed.left, placed.top, placed.left + placed.size, placed.top + placed.size)
        val rotation = if (moment.pose == SisyphusPose.WALK) {
            assets.path.slopeAngleDegrees(moment.progress, width.toDouble(), height.toDouble()).toFloat()
        } else {
            0f
        }
        val groundX = placed.left + assets.path.anchor.x.toFloat() * placed.size
        val groundY = placed.top + assets.path.anchor.y.toFloat() * placed.size
        canvas.save()
        canvas.rotate(rotation, groundX, groundY)
        canvas.drawBitmap(sprite, null, spriteDest, spritePaint)
        canvas.restore()
    }

    private fun spriteFor(pose: SisyphusPose, walkFrame: Int): Bitmap = when (pose) {
        SisyphusPose.SLEEP -> assets.sleep
        SisyphusPose.REST -> assets.rest
        SisyphusPose.WALK -> assets.walk[walkFrame.mod(assets.walk.size)]
    }

    private fun drawSky(canvas: Canvas, width: Int, height: Int, moment: SisyphusMoment) {
        val colors = skyColors(moment)
        skyPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            colors.first,
            colors.second,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)
    }

    companion object {
        fun skyColors(moment: SisyphusMoment): Pair<Int, Int> {
            val t = when (moment.pose) {
                SisyphusPose.SLEEP -> 0.0
                SisyphusPose.REST -> 1.0
                SisyphusPose.WALK -> moment.progress
            }
            return when {
                t < 0.18 -> lerpSky(DAWN, DAY, t / 0.18)
                t < 0.55 -> lerpSky(DAY, DUSK, (t - 0.18) / 0.37)
                t < 0.82 -> lerpSky(DUSK, NIGHT, (t - 0.55) / 0.27)
                else -> NIGHT
            }
        }

        private val DAWN = 0xFF1B2A4A.toInt() to 0xFFE8A87C.toInt()
        private val DAY = 0xFF7EB6D9.toInt() to 0xFFF3E6C8.toInt()
        private val DUSK = 0xFF3D2A4A.toInt() to 0xFFE07A4C.toInt()
        private val NIGHT = 0xFF07080A.toInt() to 0xFF171A21.toInt()

        private fun lerpSky(from: Pair<Int, Int>, to: Pair<Int, Int>, t: Double): Pair<Int, Int> {
            val u = t.coerceIn(0.0, 1.0)
            return lerpColor(from.first, to.first, u) to lerpColor(from.second, to.second, u)
        }

        private fun lerpColor(from: Int, to: Int, t: Double): Int {
            fun ch(shift: Int): Int {
                val a = from shr shift and 0xFF
                val b = to shr shift and 0xFF
                return (a + ((b - a) * t)).toInt().coerceIn(0, 255)
            }
            return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }
}
