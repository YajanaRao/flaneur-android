package com.yajanarao.flaneur.core

import kotlin.math.cos
import kotlin.math.sin

/**
 * Placement of one figure sprite. Offsets are relative to the foot anchor.
 *
 * The canvas applies the mirror first, then the slope rotation, both about the
 * foot anchor. Mirroring leaves the sprite's up vector on the vertical axis, so
 * the following rotation still lays that vector on the slope normal. Rotating
 * first and then mirroring would flip the lean and tilt the body off the slope.
 */
data class SisyphusFigurePose(
    val left: Double,
    val top: Double,
    val size: Double,
    val groundX: Double,
    val groundY: Double,
    val rotationDegrees: Double,
    val mirrored: Boolean,
) {
    fun mapOffset(dx: Double, dy: Double): Pair<Double, Double> {
        val mirroredX = if (mirrored) -dx else dx
        val radians = Math.toRadians(rotationDegrees)
        val cosA = cos(radians)
        val sinA = sin(radians)
        val x = mirroredX * cosA - dy * sinA
        val y = mirroredX * sinA + dy * cosA
        return x to y
    }

    fun footAnchor(): Pair<Double, Double> {
        val mapped = mapOffset(0.0, 0.0)
        return groundX + mapped.first to groundY + mapped.second
    }

    fun upVector(): Pair<Double, Double> = mapOffset(0.0, -1.0)
}

fun SisyphusPath.figurePose(
    progress: Double,
    screenWidth: Double,
    screenHeight: Double,
    mirrored: Boolean,
    rotateToSlope: Boolean,
): SisyphusFigurePose {
    val placed = placeFrame(progress, screenWidth.toFloat(), screenHeight.toFloat())
    val groundX = placed.left + anchor.x.toFloat() * placed.size
    val groundY = placed.top + anchor.y.toFloat() * placed.size
    val rotation = if (rotateToSlope) {
        slopeAngleDegrees(progress, screenWidth, screenHeight)
    } else {
        0.0
    }
    return SisyphusFigurePose(
        left = placed.left.toDouble(),
        top = placed.top.toDouble(),
        size = placed.size.toDouble(),
        groundX = groundX.toDouble(),
        groundY = groundY.toDouble(),
        rotationDegrees = rotation,
        mirrored = mirrored,
    )
}
