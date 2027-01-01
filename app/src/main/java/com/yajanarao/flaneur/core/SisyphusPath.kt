package com.yajanarao.flaneur.core

import kotlin.math.atan2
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

    fun slopeAngleDegrees(
        progress: Double,
        surfaceWidth: Double,
        surfaceHeight: Double,
    ): Double {
        if (points.size < 2 || surfaceWidth <= 0.0 || surfaceHeight <= 0.0) return 0.0
        val segmentAngles = DoubleArray(points.size - 1) { index ->
            segmentAngleDegrees(points[index], points[index + 1], surfaceWidth, surfaceHeight)
        }
        val vertexAngles = DoubleArray(points.size) { index ->
            when (index) {
                0 -> segmentAngles.first()
                points.lastIndex -> segmentAngles.last()
                else -> (segmentAngles[index - 1] + segmentAngles[index]) / 2.0
            }
        }
        val t = progress.coerceIn(0.0, 1.0)
        if (t <= 0.0) return vertexAngles.first()
        if (t >= 1.0) return vertexAngles.last()

        val lengths = DoubleArray(points.size)
        for (i in 1 until points.size) {
            lengths[i] = lengths[i - 1] + distance(points[i - 1], points[i])
        }
        val total = lengths.last().coerceAtLeast(1e-9)
        val target = t * total
        var index = 1
        while (index < lengths.size && lengths[index] < target) index++
        val segment = (lengths[index] - lengths[index - 1]).coerceAtLeast(1e-9)
        val local = ((target - lengths[index - 1]) / segment).coerceIn(0.0, 1.0)
        return vertexAngles[index - 1] + (vertexAngles[index] - vertexAngles[index - 1]) * local
    }

    fun lengthPx(surfaceWidth: Double, surfaceHeight: Double): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            total += pixelDistance(points[i - 1], points[i], surfaceWidth, surfaceHeight)
        }
        return total
    }

    fun pointAtDistanceFromStartPx(
        distanceFromStartPx: Double,
        surfaceWidth: Double,
        surfaceHeight: Double,
    ): NormPoint {
        if (points.isEmpty()) return NormPoint(0.5, 0.8)
        if (points.size == 1 || surfaceWidth <= 0.0 || surfaceHeight <= 0.0) return points.first()
        if (distanceFromStartPx <= 0.0) {
            if (distanceFromStartPx == 0.0) return points.first()
            val start = points[0]
            val next = points[1]
            val dx = (next.x - start.x) * surfaceWidth
            val dy = (next.y - start.y) * surfaceHeight
            val segment = hypot(dx, dy).coerceAtLeast(1e-9)
            val extra = -distanceFromStartPx
            return NormPoint(
                x = start.x - (dx / segment) * extra / surfaceWidth,
                y = start.y - (dy / segment) * extra / surfaceHeight,
            )
        }
        val lengths = DoubleArray(points.size)
        for (i in 1 until points.size) {
            lengths[i] = lengths[i - 1] + pixelDistance(points[i - 1], points[i], surfaceWidth, surfaceHeight)
        }
        val total = lengths.last()
        if (distanceFromStartPx >= total) {
            if (distanceFromStartPx == total) return points.last()
            val start = points[points.lastIndex - 1]
            val end = points.last()
            val dx = (end.x - start.x) * surfaceWidth
            val dy = (end.y - start.y) * surfaceHeight
            val segment = hypot(dx, dy).coerceAtLeast(1e-9)
            val extra = distanceFromStartPx - total
            return NormPoint(
                x = end.x + (dx / segment) * extra / surfaceWidth,
                y = end.y + (dy / segment) * extra / surfaceHeight,
            )
        }
        var index = 1
        while (index < lengths.size && lengths[index] < distanceFromStartPx) index++
        val start = points[index - 1]
        val end = points[index]
        val segment = (lengths[index] - lengths[index - 1]).coerceAtLeast(1e-9)
        val local = ((distanceFromStartPx - lengths[index - 1]) / segment).coerceIn(0.0, 1.0)
        return NormPoint(
            x = start.x + (end.x - start.x) * local,
            y = start.y + (end.y - start.y) * local,
        )
    }

    fun progressAtDistanceFromStartPx(
        distanceFromStartPx: Double,
        surfaceWidth: Double,
        surfaceHeight: Double,
    ): Double {
        val total = lengthPx(surfaceWidth, surfaceHeight).coerceAtLeast(1e-9)
        return (distanceFromStartPx / total).coerceIn(0.0, 1.0)
    }

    private fun pixelDistance(
        a: NormPoint,
        b: NormPoint,
        surfaceWidth: Double,
        surfaceHeight: Double,
    ): Double = hypot((b.x - a.x) * surfaceWidth, (b.y - a.y) * surfaceHeight)

    private fun segmentAngleDegrees(
        start: NormPoint,
        end: NormPoint,
        surfaceWidth: Double,
        surfaceHeight: Double,
    ): Double {
        val dx = (end.x - start.x) * surfaceWidth
        val dy = (end.y - start.y) * surfaceHeight
        return Math.toDegrees(atan2(dy, dx))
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
