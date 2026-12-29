package com.yajanarao.flaneur.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
class SearchMotion(private val scope: CoroutineScope, open: Boolean) {
    var progress by mutableFloatStateOf(if (open) 1f else 0f)
        private set
    private var settling: Job? = null

    fun track(value: Float) {
        settling?.cancel()
        progress = value.coerceIn(0f, 1f)
    }

    fun settle(open: Boolean) {
        settling?.cancel()
        val target = if (open) 1f else 0f
        if (progress == target) return
        settling = scope.launch {
            animate(progress, target, animationSpec = tween(FlaneurMotion.PRESS_MS, easing = FlaneurMotion.EaseOut)) { value, _ ->
                progress = value
            }
        }
    }
}

@Composable
fun rememberSearchMotion(open: Boolean): SearchMotion {
    val scope = rememberCoroutineScope()
    val motion = remember { SearchMotion(scope, open) }
    LaunchedEffect(open) { motion.settle(open) }
    return motion
}

@Composable
fun Modifier.searchSwipe(
    motion: SearchMotion,
    closing: Boolean,
    onStart: () -> Unit = {},
    onLongSwipe: (() -> Unit)? = null,
    onCommit: () -> Unit,
): Modifier {
    val haptic = LocalHapticFeedback.current
    return pointerInput(motion, closing) {
        val travel = 144.dp.toPx()
        var distance = 0f
        detectVerticalDragGestures(
            onDragStart = {
                distance = 0f
                onStart()
            },
            onVerticalDrag = { _, delta ->
                distance = (distance + if (closing) delta else -delta).coerceAtLeast(0f)
                motion.track(if (closing) 1f - distance / travel else distance / travel)
            },
            onDragEnd = {
                if (distance >= 32.dp.toPx()) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (distance >= travel && onLongSwipe != null) onLongSwipe() else onCommit()
                } else {
                    motion.settle(closing)
                }
            },
            onDragCancel = { motion.settle(closing) },
        )
    }
}
