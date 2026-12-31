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
import com.yajanarao.flaneur.core.SisyphusMoment
import com.yajanarao.flaneur.core.SisyphusPose
import com.yajanarao.flaneur.data.PrefsStore
import java.time.Duration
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

        private val hourTick = Runnable { if (visible) drawFrame(animate = false) }
        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!animating || !visible) return
                drawCatchUpFrame()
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
            drawFrame(animate = false)
        }

        private fun drawFrame(animate: Boolean) {
            if (width <= 0 || height <= 0) return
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
            handler.removeCallbacks(hourTick)
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            drawCatchUpFrame()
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

        private fun paint(moment: SisyphusMoment, walkFrame: Int) {
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return
            try {
                renderer.draw(canvas, width.coerceAtLeast(canvas.width), height.coerceAtLeast(canvas.height), moment, walkFrame, prefs.getTheme())
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun currentMoment(): SisyphusMoment = SisyphusDay.moment(
            now = SisyphusClock.now(this@SisyphusWallpaperService),
            zone = SisyphusClock.zone(),
            dayStart = prefs.getDayStart(),
            dayEnd = prefs.getDayEnd(),
        )

        private fun scheduleHourTick() {
            handler.removeCallbacks(hourTick)
            if (!visible) return
            val now = SisyphusClock.now(this@SisyphusWallpaperService).atZone(SisyphusClock.zone())
            val nextHour = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
            val delay = Duration.between(now, nextHour).toMillis().coerceAtLeast(1_000L)
            handler.postDelayed(hourTick, delay)
        }

        private fun stopAnimation() {
            animating = false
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
