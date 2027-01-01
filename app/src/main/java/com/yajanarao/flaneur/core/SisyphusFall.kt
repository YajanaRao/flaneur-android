package com.yajanarao.flaneur.core

import kotlin.math.PI
import kotlin.math.sin

enum class SisyphusFallPhase {
    REST,
    SLIP,
    WALK_DOWN,
    LOOK_BACK,
    BOUNCE,
    SETTLED,
}

enum class SisyphusFallSprite {
    REST,
    SLIP_00,
    SLIP_01,
    SLIP_02,
    WALK_EMPTY,
    SLEEP_EMPTY,
}

data class SisyphusFallFrame(
    val phase: SisyphusFallPhase,
    val figureProgress: Double,
    val figureSprite: SisyphusFallSprite,
    val figureMirrored: Boolean,
    val figureWalkFrame: Int,
    val figureRotateToSlope: Boolean,
    val boulderVisible: Boolean,
    val boulderDistanceFromStartPx: Double,
    val boulderTravelledPx: Double,
    val boulderRollRadians: Double,
    val boulderBouncePx: Double,
    val usesBakedRest: Boolean,
)

object SisyphusFall {
    const val FramePx: Double = 256.0
    const val RadiusPx: Double = 46.0
    const val FootAnchorPx: Double = 80.0
    const val BoulderContactXPx: Double = 178.0
    const val BoulderContactYPx: Double = 228.0
    const val BoulderPivotXPx: Double = 178.0
    const val BoulderPivotYPx: Double = 181.08
    const val OffsetFromFootPx: Double = 98.0
    const val DrawnAngleDeg: Double = 70.0
    const val BouncePeakHillPx: Double = 34.0
    const val HillArtWidthPx: Double = 1080.0

    const val RestEndMs: Long = 1_000L
    const val SlipStartMs: Long = 1_050L
    const val SlipFrameMs: Long = 220L
    const val WalkStartMs: Long = 1_700L
    const val WalkEndMs: Long = 3_550L
    const val RollStartMs: Long = 1_750L
    const val RollEndMs: Long = 4_350L
    const val LookEndMs: Long = 4_300L
    const val BounceEndMs: Long = 4_950L
    const val SequenceMs: Long = BounceEndMs
    const val WalkCycleMs: Long = 800L

    fun rollProgress(u: Double): Double {
        val t = u.coerceIn(0.0, 1.0)
        return 0.12 * t + 0.88 * t * t
    }

    fun rollRadians(distancePx: Double, radiusPx: Double): Double {
        if (radiusPx <= 0.0) return 0.0
        return -distancePx / radiusPx
    }

    fun screenRadius(frameScale: Double, screenWidth: Double): Double =
        RadiusPx * frameScale * screenWidth / FramePx

    fun settleOffsetPx(frameScale: Double, screenWidth: Double): Double =
        OffsetFromFootPx * frameScale * screenWidth / FramePx

    fun bouncePeakPx(screenWidth: Double): Double =
        BouncePeakHillPx * screenWidth / HillArtWidthPx

    fun bounceOffsetPx(elapsedMs: Long, screenWidth: Double): Double {
        if (elapsedMs < RollEndMs || elapsedMs >= BounceEndMs) return 0.0
        val peak = bouncePeakPx(screenWidth)
        val span = (BounceEndMs - RollEndMs).toDouble()
        val t = ((elapsedMs - RollEndMs) / span).coerceIn(0.0, 1.0)
        return if (t < 0.5) {
            peak * sin((t / 0.5) * PI)
        } else {
            peak * 0.45 * sin(((t - 0.5) / 0.5) * PI)
        }
    }

    fun settled(
        path: SisyphusPath,
        screenWidth: Double,
        screenHeight: Double,
    ): SisyphusFallFrame {
        val pathLength = path.lengthPx(screenWidth, screenHeight)
        val settle = settleOffsetPx(path.frameScale, screenWidth)
        val travelled = pathLength
        val radius = screenRadius(path.frameScale, screenWidth)
        return SisyphusFallFrame(
            phase = SisyphusFallPhase.SETTLED,
            figureProgress = 0.0,
            figureSprite = SisyphusFallSprite.SLEEP_EMPTY,
            figureMirrored = false,
            figureWalkFrame = 0,
            figureRotateToSlope = false,
            boulderVisible = true,
            boulderDistanceFromStartPx = settle,
            boulderTravelledPx = travelled,
            boulderRollRadians = rollRadians(travelled, radius),
            boulderBouncePx = 0.0,
            usesBakedRest = false,
        )
    }

    fun frame(
        elapsedMs: Long,
        path: SisyphusPath,
        screenWidth: Double,
        screenHeight: Double,
    ): SisyphusFallFrame {
        val t = elapsedMs.coerceAtLeast(0L)
        if (t >= SequenceMs) return settled(path, screenWidth, screenHeight)

        val pathLength = path.lengthPx(screenWidth, screenHeight)
        val settle = settleOffsetPx(path.frameScale, screenWidth)
        val radius = screenRadius(path.frameScale, screenWidth)
        val boulder = boulderState(t, pathLength, settle, radius)

        return when {
            t < SlipStartMs -> SisyphusFallFrame(
                phase = SisyphusFallPhase.REST,
                figureProgress = 1.0,
                figureSprite = SisyphusFallSprite.REST,
                figureMirrored = false,
                figureWalkFrame = 0,
                figureRotateToSlope = false,
                boulderVisible = false,
                boulderDistanceFromStartPx = pathLength + settle,
                boulderTravelledPx = 0.0,
                boulderRollRadians = 0.0,
                boulderBouncePx = 0.0,
                usesBakedRest = true,
            )
            t < WalkStartMs -> {
                val slipIndex = ((t - SlipStartMs) / SlipFrameMs).toInt().coerceIn(0, 2)
                SisyphusFallFrame(
                    phase = SisyphusFallPhase.SLIP,
                    figureProgress = 1.0,
                    figureSprite = slipSprite(slipIndex),
                    figureMirrored = false,
                    figureWalkFrame = 0,
                    figureRotateToSlope = true,
                    boulderVisible = true,
                    boulderDistanceFromStartPx = pathLength + settle,
                    boulderTravelledPx = 0.0,
                    boulderRollRadians = 0.0,
                    boulderBouncePx = 0.0,
                    usesBakedRest = false,
                )
            }
            t < WalkEndMs -> {
                val u = ((t - WalkStartMs).toDouble() / (WalkEndMs - WalkStartMs).toDouble()).coerceIn(0.0, 1.0)
                val progress = 1.0 - u
                val walked = u * pathLength
                val cyclePx = pathLength * (WalkCycleMs.toDouble() / (WalkEndMs - WalkStartMs).toDouble())
                val walkFrame = if (cyclePx <= 0.0) 0 else ((walked / cyclePx) * 8.0).toInt().mod(8)
                SisyphusFallFrame(
                    phase = SisyphusFallPhase.WALK_DOWN,
                    figureProgress = progress,
                    figureSprite = SisyphusFallSprite.WALK_EMPTY,
                    figureMirrored = true,
                    figureWalkFrame = walkFrame,
                    figureRotateToSlope = true,
                    boulderVisible = true,
                    boulderDistanceFromStartPx = boulder.distanceFromStartPx,
                    boulderTravelledPx = boulder.travelledPx,
                    boulderRollRadians = boulder.rollRadians,
                    boulderBouncePx = 0.0,
                    usesBakedRest = false,
                )
            }
            t < LookEndMs -> {
                val lookU = (t - WalkEndMs).toDouble() / (LookEndMs - WalkEndMs).toDouble()
                SisyphusFallFrame(
                    phase = SisyphusFallPhase.LOOK_BACK,
                    figureProgress = 0.0,
                    figureSprite = if (lookU < 0.5) SisyphusFallSprite.SLIP_01 else SisyphusFallSprite.SLIP_02,
                    figureMirrored = true,
                    figureWalkFrame = 0,
                    figureRotateToSlope = true,
                    boulderVisible = true,
                    boulderDistanceFromStartPx = boulder.distanceFromStartPx,
                    boulderTravelledPx = boulder.travelledPx,
                    boulderRollRadians = boulder.rollRadians,
                    boulderBouncePx = 0.0,
                    usesBakedRest = false,
                )
            }
            else -> SisyphusFallFrame(
                phase = if (t < RollEndMs) SisyphusFallPhase.LOOK_BACK else SisyphusFallPhase.BOUNCE,
                figureProgress = 0.0,
                figureSprite = SisyphusFallSprite.SLEEP_EMPTY,
                figureMirrored = false,
                figureWalkFrame = 0,
                figureRotateToSlope = false,
                boulderVisible = true,
                boulderDistanceFromStartPx = boulder.distanceFromStartPx,
                boulderTravelledPx = boulder.travelledPx,
                boulderRollRadians = boulder.rollRadians,
                boulderBouncePx = bounceOffsetPx(t, screenWidth),
                usesBakedRest = false,
            )
        }
    }

    private fun slipSprite(index: Int): SisyphusFallSprite = when (index) {
        0 -> SisyphusFallSprite.SLIP_00
        1 -> SisyphusFallSprite.SLIP_01
        else -> SisyphusFallSprite.SLIP_02
    }

    private data class BoulderState(
        val distanceFromStartPx: Double,
        val travelledPx: Double,
        val rollRadians: Double,
    )

    private fun boulderState(
        elapsedMs: Long,
        pathLength: Double,
        settle: Double,
        radius: Double,
    ): BoulderState {
        val startDistance = pathLength + settle
        if (elapsedMs < RollStartMs) {
            return BoulderState(startDistance, 0.0, 0.0)
        }
        if (elapsedMs >= RollEndMs) {
            return BoulderState(settle, pathLength, rollRadians(pathLength, radius))
        }
        val u = (elapsedMs - RollStartMs).toDouble() / (RollEndMs - RollStartMs).toDouble()
        val travelled = rollProgress(u) * pathLength
        return BoulderState(
            distanceFromStartPx = startDistance - travelled,
            travelledPx = travelled,
            rollRadians = rollRadians(travelled, radius),
        )
    }
}

data class SisyphusFallMemory(
    val playedEndEpochMs: Long? = null,
)

enum class SisyphusNightAction {
    CLIMB,
    REST_AT_SUMMIT,
    PLAY_FALL,
    SETTLED_SLEEP,
}

object SisyphusFallPlayback {
    fun resetIfDayStarted(
        nowEpochMs: Long,
        nightBounds: Pair<Long, Long>?,
        memory: SisyphusFallMemory,
    ): SisyphusFallMemory {
        if (nightBounds == null) return SisyphusFallMemory()
        val played = memory.playedEndEpochMs ?: return memory
        return if (played != nightBounds.first) SisyphusFallMemory() else memory
    }

    fun action(
        visible: Boolean,
        nightBounds: Pair<Long, Long>?,
        memory: SisyphusFallMemory,
        fallPlaying: Boolean,
    ): SisyphusNightAction {
        if (nightBounds == null) return SisyphusNightAction.CLIMB
        if (fallPlaying && visible) return SisyphusNightAction.PLAY_FALL
        val played = memory.playedEndEpochMs == nightBounds.first
        if (played) return SisyphusNightAction.SETTLED_SLEEP
        if (visible) return SisyphusNightAction.PLAY_FALL
        return SisyphusNightAction.REST_AT_SUMMIT
    }

    fun markPlayed(nightBounds: Pair<Long, Long>): SisyphusFallMemory =
        SisyphusFallMemory(playedEndEpochMs = nightBounds.first)
}
