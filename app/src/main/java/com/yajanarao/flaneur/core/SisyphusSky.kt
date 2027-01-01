package com.yajanarao.flaneur.core

import kotlin.math.pow

data class SkyGradient(
    val top: Int,
    val horizon: Int,
)

object SisyphusSky {
    const val DawnTop: Int = 0xFF1B2A4A.toInt()
    const val DawnHorizon: Int = 0xFFE8A87C.toInt()
    const val DayTop: Int = 0xFFD5E4F0.toInt()
    const val DayHorizon: Int = 0xFFF7F8F6.toInt()
    const val DuskTop: Int = 0xFF3D2A4A.toInt()
    const val DuskHorizon: Int = 0xFFE07A4C.toInt()
    const val NightTop: Int = 0xFF07080A.toInt()
    const val NightHorizon: Int = 0xFF171A21.toInt()
    const val DarkSilhouette: Int = 0xFF1A1C1E.toInt()

    val Dawn = SkyGradient(DawnTop, DawnHorizon)
    val Day = SkyGradient(DayTop, DayHorizon)
    val Dusk = SkyGradient(DuskTop, DuskHorizon)
    val Night = SkyGradient(NightTop, NightHorizon)

    fun colors(moment: SisyphusMoment): SkyGradient {
        val t = when (moment.pose) {
            SisyphusPose.SLEEP -> 0.0
            SisyphusPose.REST -> 1.0
            SisyphusPose.WALK -> moment.progress
        }
        return when {
            t < 0.22 -> lerp(Dawn, Day, t / 0.22)
            t < 0.55 -> Day
            t < 0.70 -> lerp(Day, Dusk, (t - 0.55) / 0.15)
            t < 0.85 -> lerp(Dusk, Night, (t - 0.70) / 0.15)
            else -> Night
        }
    }

    fun silhouette(theme: FlaneurTheme, sky: SkyGradient): Int {
        val themeInk = theme.palette.text.toInt()
        val skyLight = (relativeLuminance(sky.top) + relativeLuminance(sky.horizon)) / 2.0
        val amount = smoothstep(0.38, 0.72, skyLight)
        return lerpColor(themeInk, DarkSilhouette, amount)
    }

    fun contrastRatio(foreground: Int, background: Int): Double {
        val lighter = maxOf(relativeLuminance(foreground), relativeLuminance(background))
        val darker = minOf(relativeLuminance(foreground), relativeLuminance(background))
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun lerp(from: SkyGradient, to: SkyGradient, t: Double): SkyGradient =
        SkyGradient(lerpColor(from.top, to.top, t), lerpColor(from.horizon, to.horizon, t))

    fun lerpColor(from: Int, to: Int, t: Double): Int {
        val u = t.coerceIn(0.0, 1.0)
        if (u <= 0.0) return from
        if (u >= 1.0) return to
        val a = rgbToOklab(from)
        val b = rgbToOklab(to)
        return oklabToRgb(
            a[0] + (b[0] - a[0]) * u,
            a[1] + (b[1] - a[1]) * u,
            a[2] + (b[2] - a[2]) * u,
        )
    }

    private fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    private fun relativeLuminance(color: Int): Double {
        fun channel(shift: Int): Double {
            val c = ((color shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun rgbToOklab(color: Int): DoubleArray {
        fun lin(shift: Int): Double {
            val c = ((color shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val r = lin(16)
        val g = lin(8)
        val b = lin(0)
        val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
        val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
        val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b
        val l_ = Math.cbrt(l)
        val m_ = Math.cbrt(m)
        val s_ = Math.cbrt(s)
        return doubleArrayOf(
            0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_,
            1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_,
            0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_,
        )
    }

    private fun oklabToRgb(L: Double, a: Double, b: Double): Int {
        val l_ = L + 0.3963377774 * a + 0.2158037573 * b
        val m_ = L - 0.1055613458 * a - 0.0638541728 * b
        val s_ = L - 0.0894841775 * a - 1.2914855480 * b
        val l = l_ * l_ * l_
        val m = m_ * m_ * m_
        val s = s_ * s_ * s_
        fun encode(c: Double): Int {
            val v = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1.0 / 2.4) - 0.055
            return (v * 255.0).toInt().coerceIn(0, 255)
        }
        val r = encode(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s)
        val g = encode(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s)
        val bch = encode(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bch
    }
}
