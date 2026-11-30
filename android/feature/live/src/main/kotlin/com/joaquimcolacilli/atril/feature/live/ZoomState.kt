package com.joaquimcolacilli.atril.feature.live

import androidx.compose.runtime.Immutable
import kotlin.math.abs

enum class PanDirection {
    Up,
    Down,
    Left,
    Right,
}

sealed interface ZoomAction {
    data object In : ZoomAction

    data object Out : ZoomAction

    data object Reset : ZoomAction

    data object SlideChanged : ZoomAction

    data class Pan(
        val direction: PanDirection,
    ) : ZoomAction
}

@Immutable
data class ZoomState(
    val step: Int,
    val x: Float,
    val y: Float,
) {
    val scale: Float get() = LEVELS[step]

    val zoomed: Boolean get() = step > 0

    val canZoomIn: Boolean get() = step < LEVELS.lastIndex

    fun zoomIn(): ZoomState = at(minOf(step + 1, LEVELS.lastIndex))

    fun zoomOut(): ZoomState = at(maxOf(step - 1, 0))

    fun pan(direction: PanDirection): ZoomState {
        if (!zoomed) return this
        val move = PAN_FRACTION / scale
        val (dx, dy) =
            when (direction) {
                PanDirection.Up -> 0f to -1f
                PanDirection.Down -> 0f to 1f
                PanDirection.Left -> -1f to 0f
                PanDirection.Right -> 1f to 0f
            }
        return copy(x = clamp(x + dx * move, scale), y = clamp(y + dy * move, scale))
    }

    fun canPan(direction: PanDirection): Boolean {
        val moved = pan(direction)
        return abs(moved.x - x) > EPSILON || abs(moved.y - y) > EPSILON
    }

    fun slideChanged(): ZoomState = if (!zoomed) None else ZoomState(step, CENTER, clamp(0f, scale))

    fun apply(action: ZoomAction): ZoomState =
        when (action) {
            ZoomAction.In -> zoomIn()
            ZoomAction.Out -> zoomOut()
            ZoomAction.Reset -> None
            ZoomAction.SlideChanged -> slideChanged()
            is ZoomAction.Pan -> pan(action.direction)
        }

    private fun at(next: Int): ZoomState {
        if (next == 0) return None
        val nextScale = LEVELS[next]
        return ZoomState(next, clamp(x, nextScale), clamp(y, nextScale))
    }

    companion object {
        val LEVELS = listOf(1f, 1.5f, 2f, 2.5f, 3f)
        val None = ZoomState(0, 0.5f, 0.5f)
        private const val CENTER = 0.5f
        private const val PAN_FRACTION = 0.2f
        private const val EPSILON = 1e-6f

        private fun clamp(
            value: Float,
            scale: Float,
        ): Float {
            val half = 1f / (2f * scale)
            return value.coerceIn(half, 1f - half)
        }
    }
}
