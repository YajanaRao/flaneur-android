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
import com.yajanarao.flaneur.core.SisyphusFallFrame
import com.yajanarao.flaneur.core.SisyphusFallSprite
import com.yajanarao.flaneur.core.SisyphusMoment
import com.yajanarao.flaneur.core.SisyphusPose
import com.yajanarao.flaneur.core.SisyphusSky
import com.yajanarao.flaneur.core.figurePose
import com.yajanarao.flaneur.core.placeFrame
import kotlin.math.cos
import kotlin.math.sin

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
        drawBackdrop(canvas, width, height, moment, theme)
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

    fun drawFall(
        canvas: Canvas,
        width: Int,
        height: Int,
        skyMoment: SisyphusMoment,
        frame: SisyphusFallFrame,
        theme: FlaneurTheme,
    ) {
        if (width <= 0 || height <= 0) return
        drawBackdrop(canvas, width, height, skyMoment, theme)
        if (frame.usesBakedRest) {
            drawFigure(
                canvas = canvas,
                width = width,
                height = height,
                sprite = assets.rest,
                progress = 1.0,
                mirrored = false,
                rotateToSlope = false,
            )
            return
        }
        if (frame.boulderVisible) {
            drawBoulder(canvas, width, height, frame)
        }
        drawFigure(
            canvas = canvas,
            width = width,
            height = height,
            sprite = fallSprite(frame),
            progress = frame.figureProgress,
            mirrored = frame.figureMirrored,
            rotateToSlope = frame.figureRotateToSlope,
        )
    }

    private fun drawBackdrop(
        canvas: Canvas,
        width: Int,
        height: Int,
        moment: SisyphusMoment,
        theme: FlaneurTheme,
    ) {
        drawSky(canvas, width, height, moment)
        val sky = SisyphusSky.colors(moment)
        val ink = SisyphusSky.silhouette(theme, sky)
        spritePaint.colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
        hillSrc.set(0, 0, assets.hill.width, assets.hill.height)
        hillDest.set(0, 0, width, height)
        canvas.drawBitmap(assets.hill, hillSrc, hillDest, spritePaint)
    }

    private fun spriteFor(pose: SisyphusPose, walkFrame: Int): Bitmap = when (pose) {
        SisyphusPose.SLEEP -> assets.sleep
        SisyphusPose.REST -> assets.rest
        SisyphusPose.WALK -> assets.walk[walkFrame.mod(assets.walk.size)]
    }

    private fun fallSprite(frame: SisyphusFallFrame): Bitmap = when (frame.figureSprite) {
        SisyphusFallSprite.REST -> assets.rest
        SisyphusFallSprite.SLIP_00 -> assets.slip[0]
        SisyphusFallSprite.SLIP_01 -> assets.slip[1]
        SisyphusFallSprite.SLIP_02 -> assets.slip[2]
        SisyphusFallSprite.WALK_EMPTY -> assets.walkEmpty[frame.figureWalkFrame.mod(assets.walkEmpty.size)]
        SisyphusFallSprite.SLEEP_EMPTY -> assets.sleepEmpty
    }

    private fun drawFigure(
        canvas: Canvas,
        width: Int,
        height: Int,
        sprite: Bitmap,
        progress: Double,
        mirrored: Boolean,
        rotateToSlope: Boolean,
    ) {
        val pose = assets.path.figurePose(
            progress = progress,
            screenWidth = width.toDouble(),
            screenHeight = height.toDouble(),
            mirrored = mirrored,
            rotateToSlope = rotateToSlope,
        )
        spriteDest.set(
            pose.left.toFloat(),
            pose.top.toFloat(),
            (pose.left + pose.size).toFloat(),
            (pose.top + pose.size).toFloat(),
        )
        val groundX = pose.groundX.toFloat()
        val groundY = pose.groundY.toFloat()
        canvas.save()
        canvas.translate(groundX, groundY)
        // Mirror before rotating. Canvas applies the last call first, so scale
        // is posted after rotate: the sprite is mirrored about the foot, then
        // rotated by the slope angle. The up vector stays on the slope normal.
        canvas.rotate(pose.rotationDegrees.toFloat())
        if (pose.mirrored) canvas.scale(-1f, 1f)
        canvas.translate(-groundX, -groundY)
        canvas.drawBitmap(sprite, null, spriteDest, spritePaint)
        canvas.restore()
    }

    private fun drawBoulder(
        canvas: Canvas,
        width: Int,
        height: Int,
        frame: SisyphusFallFrame,
    ) {
        val size = (assets.path.frameScale * width).toFloat()
        val progress = assets.path.progressAtDistanceFromStartPx(
            frame.boulderDistanceFromStartPx.coerceAtLeast(0.0),
            width.toDouble(),
            height.toDouble(),
        )
        val point = assets.path.pointAtDistanceFromStartPx(
            frame.boulderDistanceFromStartPx,
            width.toDouble(),
            height.toDouble(),
        )
        val slope = assets.path.slopeAngleDegrees(progress, width.toDouble(), height.toDouble())
        val slopeRad = Math.toRadians(slope)
        val normalX = sin(slopeRad).toFloat()
        val normalY = (-cos(slopeRad)).toFloat()
        val contactX = (point.x * width).toFloat() + normalX * frame.boulderBouncePx.toFloat()
        val contactY = (point.y * height).toFloat() + normalY * frame.boulderBouncePx.toFloat()
        val left = contactX - assets.boulderArt.contactX.toFloat() * size
        val top = contactY - assets.boulderArt.contactY.toFloat() * size
        spriteDest.set(left, top, left + size, top + size)
        val pivotX = left + assets.boulderArt.pivotX.toFloat() * size
        val pivotY = top + assets.boulderArt.pivotY.toFloat() * size
        canvas.save()
        canvas.rotate(slope.toFloat(), contactX, contactY)
        canvas.rotate(Math.toDegrees(frame.boulderRollRadians).toFloat(), pivotX, pivotY)
        canvas.drawBitmap(assets.boulder, null, spriteDest, spritePaint)
        canvas.restore()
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
