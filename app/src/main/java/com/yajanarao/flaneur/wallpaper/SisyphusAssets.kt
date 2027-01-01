package com.yajanarao.flaneur.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.yajanarao.flaneur.core.SisyphusFall
import com.yajanarao.flaneur.core.SisyphusPath
import org.json.JSONObject

data class SisyphusBoulderArt(
    val pivotX: Double,
    val pivotY: Double,
    val contactX: Double,
    val contactY: Double,
    val radiusPx: Double,
)

class SisyphusAssets(context: Context) {
    val hill: Bitmap = decode(context, "hill.png")
    val walk: List<Bitmap> = (0 until 12).map { decode(context, "walk_%02d.png".format(it)) }
    val walkEmpty: List<Bitmap> = (0 until 8).map { decode(context, "walk_empty_%02d.png".format(it)) }
    val slip: List<Bitmap> = (0 until 3).map { decode(context, "slip_%02d.png".format(it)) }
    val rest: Bitmap = decode(context, "rest.png")
    val restEmpty: Bitmap = decode(context, "rest_empty.png")
    val sleep: Bitmap = decode(context, "sleep.png")
    val sleepEmpty: Bitmap = decode(context, "sleep_empty.png")
    val boulder: Bitmap = decode(context, "boulder.png")
    val path: SisyphusPath = readPath(context)
    val boulderArt: SisyphusBoulderArt = readBoulder(context)

    fun recycle() {
        hill.recycle()
        walk.forEach { it.recycle() }
        walkEmpty.forEach { it.recycle() }
        slip.forEach { it.recycle() }
        rest.recycle()
        restEmpty.recycle()
        sleep.recycle()
        sleepEmpty.recycle()
        boulder.recycle()
    }

    companion object {
        private const val DIR = "sisyphus"

        private fun decode(context: Context, name: String): Bitmap {
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            return context.assets.open("$DIR/$name").use { stream ->
                requireNotNull(BitmapFactory.decodeStream(stream, null, options)) { name }
            }
        }

        private fun readPath(context: Context): SisyphusPath {
            val json = context.assets.open("$DIR/path.json").bufferedReader().use { it.readText() }
            val obj = JSONObject(json)
            val pointsJson = obj.getJSONArray("points")
            val points = buildList {
                for (i in 0 until pointsJson.length()) {
                    val pair = pointsJson.getJSONArray(i)
                    add(pair.getDouble(0) to pair.getDouble(1))
                }
            }
            val anchorJson = obj.getJSONArray("anchor")
            return SisyphusPath.parse(
                points = points,
                anchor = anchorJson.getDouble(0) to anchorJson.getDouble(1),
                frameScale = obj.getDouble("frameScale"),
            )
        }

        private fun readBoulder(context: Context): SisyphusBoulderArt {
            val json = context.assets.open("$DIR/boulder.json").bufferedReader().use { it.readText() }
            val obj = JSONObject(json)
            val pivot = obj.getJSONArray("pivotPx")
            val contact = obj.getJSONArray("groundContactPx")
            return SisyphusBoulderArt(
                pivotX = pivot.getDouble(0) / SisyphusFall.FramePx,
                pivotY = pivot.getDouble(1) / SisyphusFall.FramePx,
                contactX = contact.getDouble(0) / SisyphusFall.FramePx,
                contactY = contact.getDouble(1) / SisyphusFall.FramePx,
                radiusPx = obj.getDouble("radiusPx"),
            )
        }
    }
}
