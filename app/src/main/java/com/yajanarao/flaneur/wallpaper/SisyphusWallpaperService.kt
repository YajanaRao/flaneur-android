package com.yajanarao.flaneur.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.yajanarao.flaneur.core.SisyphusDay
import com.yajanarao.flaneur.core.SisyphusFall
import com.yajanarao.flaneur.core.SisyphusFallFrame
import com.yajanarao.flaneur.core.SisyphusFallMemory
import com.yajanarao.flaneur.core.SisyphusFallPlayback
import com.yajanarao.flaneur.core.SisyphusMoment
import com.yajanarao.flaneur.core.SisyphusNightAction
import com.yajanarao.flaneur.core.SisyphusPose
import com.yajanarao.flaneur.data.PrefsStore
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

class SisyphusWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = SisyphusEngine()

    inner class SisyphusEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {
        private val handler = Handler(Looper.getMainLooper())
        private val prefs = PrefsStore(this@SisyphusWallpaperService)
        private val assets = SisyphusAssets(this@SisyphusWallpaperService)
        private val renderer = SisyphusRenderer(assets)
        private var visible = false
        private var receiverRegistered = false
        private var width = 0
        private var height = 0
        private var lastDrawn: SisyphusMoment? = null
        private var catchUpFrom: SisyphusMoment? = null
        private var catchUpStartedAt = 0L
        private var animating = false
        private var fallPlaying = false
        private var fallStartedAt = 0L

        private val hourTick = Runnable { if (visible) drawFrame(animate = false) }
        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!animating || !visible) return
                if (fallPlaying) drawFallFrame() else drawCatchUpFrame()
            }
        }
        private val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (visible) drawFrame(animate = true)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            prefs.registerListener(this)
        }

        override fun onDestroy() {
            visible = false
            stopCallbacks()
            unregisterTimeReceiver()
            prefs.unregisterListener(this)
            assets.recycle()
            super.onDestroy()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                registerTimeReceiver()
                drawFrame(animate = true)
            } else {
                stopCallbacks()
                unregisterTimeReceiver()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
            this.width = width
            this.height = height
            drawFrame(animate = false)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            stopCallbacks()
            super.onSurfaceDestroyed(holder)
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            if (key == "sisyphus_fall_played_end") return
            drawFrame(animate = false)
        }

        private fun drawFrame(animate: Boolean) {
            if (width <= 0 || height <= 0) return
            val now = SisyphusClock.now(this@SisyphusWallpaperService)
            val night = nightBounds(now)
            var memory = currentMemory()
            memory = SisyphusFallPlayback.resetIfDayStarted(now.toEpochMilli(), night, memory)
            persistMemory(memory)
            val action = SisyphusFallPlayback.action(visible, night, memory, fallPlaying)
            when (action) {
                SisyphusNightAction.CLIMB -> drawClimb(animate)
                SisyphusNightAction.PLAY_FALL -> {
                    if (!fallPlaying) startFall()
                }
                SisyphusNightAction.SETTLED_SLEEP -> {
                    stopAnimation()
                    paintSettled(currentMoment())
                    lastDrawn = currentMoment()
                    scheduleHourTick()
                }
                SisyphusNightAction.REST_AT_SUMMIT -> {
                    stopAnimation()
                    paint(SisyphusMoment(1.0, SisyphusPose.REST), walkFrame = 0)
                    lastDrawn = SisyphusMoment(1.0, SisyphusPose.REST)
                    scheduleHourTick()
                }
            }
        }

        private fun drawClimb(animate: Boolean) {
            val target = currentMoment()
            val previous = lastDrawn
            if (animate && previous != null && shouldCatchUp(previous, target)) {
                startCatchUp(previous, target)
            } else {
                stopAnimation()
                paint(target, walkFrame = 0)
                lastDrawn = target
                scheduleHourTick()
            }
        }

        private fun shouldCatchUp(from: SisyphusMoment, to: SisyphusMoment): Boolean {
            if (from.pose != to.pose && to.pose != SisyphusPose.WALK && from.pose != SisyphusPose.WALK) {
                return from.progress != to.progress
            }
            return kotlin.math.abs(from.progress - to.progress) > 0.0005 || from.pose != to.pose
        }

        private fun startCatchUp(from: SisyphusMoment, to: SisyphusMoment) {
            catchUpFrom = from
            catchUpStartedAt = SystemClock.uptimeMillis()
            animating = true
            fallPlaying = false
            handler.removeCallbacks(hourTick)
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            drawCatchUpFrame()
        }

        private fun startFall() {
            stopAnimation()
            fallPlaying = true
            animating = true
            fallStartedAt = SystemClock.uptimeMillis()
            handler.removeCallbacks(hourTick)
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            drawFallFrame()
        }

        private fun drawCatchUpFrame() {
            val from = catchUpFrom ?: return
            val target = currentMoment()
            val elapsed = SystemClock.uptimeMillis() - catchUpStartedAt
            val t = (elapsed / CATCH_UP_MS.toFloat()).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t)
            val progress = from.progress + (target.progress - from.progress) * eased
            val pose = if (t < 1f && (from.pose == SisyphusPose.WALK || target.pose == SisyphusPose.WALK)) {
                SisyphusPose.WALK
            } else {
                target.pose
            }
            val walkFrame = ((elapsed / 80L) % 12L).toInt()
            paint(SisyphusMoment(progress, pose), walkFrame)
            if (t >= 1f) {
                animating = false
                lastDrawn = target
                paint(target, walkFrame = 0)
                scheduleHourTick()
            } else if (visible) {
                Choreographer.getInstance().postFrameCallback(frameCallback)
            }
        }

        private fun drawFallFrame() {
            val elapsed = SystemClock.uptimeMillis() - fallStartedAt
            val sky = currentMoment()
            val frame = SisyphusFall.frame(
                elapsedMs = elapsed,
                path = assets.path,
                screenWidth = width.toDouble(),
                screenHeight = height.toDouble(),
            )
            paintFall(sky, frame)
            if (elapsed >= SisyphusFall.SequenceMs) {
                val night = nightBounds(SisyphusClock.now(this@SisyphusWallpaperService))
                if (night != null) persistMemory(SisyphusFallPlayback.markPlayed(night))
                fallPlaying = false
                animating = false
                lastDrawn = sky
                paintSettled(sky)
                scheduleHourTick()
            } else if (visible) {
                Choreographer.getInstance().postFrameCallback(frameCallback)
            }
        }

        private fun paint(moment: SisyphusMoment, walkFrame: Int) {
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return
            try {
                renderer.draw(canvas, width.coerceAtLeast(canvas.width), height.coerceAtLeast(canvas.height), moment, walkFrame, prefs.getTheme())
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun paintFall(sky: SisyphusMoment, frame: SisyphusFallFrame) {
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return
            try {
                renderer.drawFall(
                    canvas,
                    width.coerceAtLeast(canvas.width),
                    height.coerceAtLeast(canvas.height),
                    sky,
                    frame,
                    prefs.getTheme(),
                )
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun paintSettled(sky: SisyphusMoment) {
            paintFall(
                sky = if (sky.pose == SisyphusPose.SLEEP) sky else SisyphusMoment(1.0, SisyphusPose.REST),
                frame = SisyphusFall.settled(assets.path, width.toDouble(), height.toDouble()),
            )
        }

        private fun currentMoment(): SisyphusMoment = SisyphusDay.moment(
            now = SisyphusClock.now(this@SisyphusWallpaperService),
            zone = SisyphusClock.zone(),
            dayStart = prefs.getDayStart(),
            dayEnd = prefs.getDayEnd(),
        )

        private fun nightBounds(now: Instant): Pair<Long, Long>? =
            SisyphusDay.nightBounds(now, SisyphusClock.zone(), prefs.getDayStart(), prefs.getDayEnd())
                ?.let { it.first.toEpochMilli() to it.second.toEpochMilli() }

        private fun currentMemory(): SisyphusFallMemory =
            SisyphusFallMemory(playedEndEpochMs = prefs.getFallPlayedEndEpochMs())

        private fun persistMemory(memory: SisyphusFallMemory) {
            if (prefs.getFallPlayedEndEpochMs() != memory.playedEndEpochMs) {
                prefs.setFallPlayedEndEpochMs(memory.playedEndEpochMs)
            }
        }

        private fun scheduleHourTick() {
            handler.removeCallbacks(hourTick)
            if (!visible) return
            val nowInstant = SisyphusClock.now(this@SisyphusWallpaperService)
            val now = nowInstant.atZone(SisyphusClock.zone())
            val nextHour = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
            var delay = Duration.between(now, nextHour).toMillis().coerceAtLeast(1_000L)
            val night = SisyphusDay.nightBounds(nowInstant, SisyphusClock.zone(), prefs.getDayStart(), prefs.getDayEnd())
            if (night == null) {
                val end = SisyphusDay.climbWindow(now, prefs.getDayStart(), prefs.getDayEnd()).second.toInstant()
                val untilEnd = Duration.between(nowInstant, end).toMillis()
                if (untilEnd in 1 until delay) delay = untilEnd
            } else {
                val untilStart = Duration.between(nowInstant, Instant.ofEpochMilli(night.second.toEpochMilli())).toMillis()
                if (untilStart in 1 until delay) delay = untilStart
            }
            handler.postDelayed(hourTick, delay)
        }

        private fun stopAnimation() {
            animating = false
            fallPlaying = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }

        private fun stopCallbacks() {
            stopAnimation()
            handler.removeCallbacks(hourTick)
        }

        private fun registerTimeReceiver() {
            if (receiverRegistered) return
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
            }
            ContextCompat.registerReceiver(
                this@SisyphusWallpaperService,
                timeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }

        private fun unregisterTimeReceiver() {
            if (!receiverRegistered) return
            runCatching { this@SisyphusWallpaperService.unregisterReceiver(timeReceiver) }
            receiverRegistered = false
        }
    }

    companion object {
        private const val CATCH_UP_MS = 1_500L
    }
}
