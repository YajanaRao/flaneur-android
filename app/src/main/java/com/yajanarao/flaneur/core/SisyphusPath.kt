package com.yajanarao.flaneur.core

import kotlin.math.hypot

data class NormPoint(
    val x: Double,
    val y: Double,
)

data class SisyphusPath(
    val points: List<NormPoint>,
    val anchor: NormPoint,
    val frameScale: Double,
) {
    fun interpolate(progress: Double): NormPoint {
        if (points.isEmpty()) return NormPoint(0.5, 0.8)
        if (points.size == 1) return points.first()
        val t = progress.coerceIn(0.0, 1.0)
        if (t <= 0.0) return points.first()
        if (t >= 1.0) return points.last()

        val lengths = DoubleArray(points.size)
        for (i in 1 until points.size) {
            lengths[i] = lengths[i - 1] + distance(points[i - 1], points[i])
        }
        val total = lengths.last().coerceAtLeast(1e-9)
        val target = t * total
        var index = 1
        while (index < lengths.size && lengths[index] < target) index++
        val start = points[index - 1]
        val end = points[index]
        val segment = (lengths[index] - lengths[index - 1]).coerceAtLeast(1e-9)
        val local = ((target - lengths[index - 1]) / segment).coerceIn(0.0, 1.0)
        return NormPoint(
            x = start.x + (end.x - start.x) * local,
            y = start.y + (end.y - start.y) * local,
        )
    }

    companion object {
        fun parse(
            points: List<Pair<Double, Double>>,
            anchor: Pair<Double, Double>,
            frameScale: Double,
        ): SisyphusPath = SisyphusPath(
            points = points.map { NormPoint(it.first, it.second) },
            anchor = NormPoint(anchor.first, anchor.second),
            frameScale = frameScale,
        )

        private fun distance(a: NormPoint, b: NormPoint): Double = hypot(b.x - a.x, b.y - a.y)
    }
}

data class SisyphusFramePlacement(
    val left: Float,
    val top: Float,
    val size: Float,
)

fun SisyphusPath.placeFrame(
    progress: Double,
    screenWidth: Float,
    screenHeight: Float,
): SisyphusFramePlacement {
    val point = interpolate(progress)
    val size = (frameScale * screenWidth).toFloat()
    val groundX = (point.x * screenWidth).toFloat()
    val groundY = (point.y * screenHeight).toFloat()
    return SisyphusFramePlacement(
        left = groundX - (anchor.x * size).toFloat(),
        top = groundY - (anchor.y * size).toFloat(),
        size = size,
    )
}
