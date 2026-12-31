package com.yajanarao.flaneur.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.yajanarao.flaneur.core.SisyphusPath
import org.json.JSONObject

class SisyphusAssets(context: Context) {
    val hill: Bitmap = decode(context, "hill.png")
    val walk: List<Bitmap> = (0 until 12).map { decode(context, "walk_%02d.png".format(it)) }
    val rest: Bitmap = decode(context, "rest.png")
    val sleep: Bitmap = decode(context, "sleep.png")
    val path: SisyphusPath = readPath(context)

    fun recycle() {
        hill.recycle()
        walk.forEach { it.recycle() }
        rest.recycle()
        sleep.recycle()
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
    }
}
