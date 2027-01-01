package com.yajanarao.flaneur.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import com.yajanarao.flaneur.core.FlaneurTheme
import com.yajanarao.flaneur.core.SisyphusDay
import com.yajanarao.flaneur.core.SisyphusFall
import com.yajanarao.flaneur.core.SisyphusMoment
import com.yajanarao.flaneur.core.SisyphusPose
import java.io.File

class SisyphusStillReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val pending = goAsync()
        Thread {
            try {
                render(context, intent)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun render(context: Context, intent: Intent) {
        val width = intent.getIntExtra(EXTRA_WIDTH, 1080)
        val height = intent.getIntExtra(EXTRA_HEIGHT, 1920)
        val assets = SisyphusAssets(context)
        val renderer = SisyphusRenderer(assets)
        val dir = File(context.getExternalFilesDir(null), "fall-stills").apply { mkdirs() }
        val moments = listOf(
            "01-rest" to 400L,
            "02-slip" to 1_300L,
            "03-early-roll" to 2_200L,
            "04-mid-roll" to 3_100L,
            "05-look-back" to 3_800L,
            "06-bounce-1" to 4_500L,
            "07-bounce-2" to 4_800L,
            "08-settled-sleep" to 5_100L,
        )
        val night = SisyphusMoment(1.0, SisyphusPose.REST)
        for ((name, elapsed) in moments) {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val frame = SisyphusFall.frame(elapsed, assets.path, width.toDouble(), height.toDouble())
            renderer.drawFall(Canvas(bitmap), width, height, night, frame, FlaneurTheme.OBSIDIAN)
            File(dir, "fall-$name.png").outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
        }
        val noon = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val day = SisyphusDay.moment(
            now = java.time.Instant.parse("2026-06-15T12:00:00Z"),
            zone = java.time.ZoneOffset.UTC,
            dayStart = java.time.LocalTime.of(6, 0),
            dayEnd = java.time.LocalTime.of(23, 0),
        )
        renderer.draw(Canvas(noon), width, height, day, 0, FlaneurTheme.OBSIDIAN)
        File(dir, "after-1200-obsidian.png").outputStream().use { out ->
            noon.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        noon.recycle()
        assets.recycle()
        File(dir, "done.txt").writeText("ok")
    }

    companion object {
        const val ACTION = "com.yajanarao.flaneur.DEBUG_RENDER_STILLS"
        const val EXTRA_WIDTH = "width"
        const val EXTRA_HEIGHT = "height"
    }
}
