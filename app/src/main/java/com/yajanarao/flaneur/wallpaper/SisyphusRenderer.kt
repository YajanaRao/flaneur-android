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
import com.yajanarao.flaneur.core.SisyphusSky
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
        val sky = SisyphusSky.colors(moment)
        val ink = SisyphusSky.silhouette(theme, sky)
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
        val colors = SisyphusSky.colors(moment)
        skyPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            colors.top,
            colors.horizon,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)
    }
}
