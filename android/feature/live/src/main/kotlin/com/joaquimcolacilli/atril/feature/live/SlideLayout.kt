package com.joaquimcolacilli.atril.feature.live

import androidx.compose.runtime.Immutable
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class LayoutRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width

    val bottom: Float get() = y + height
}

@Immutable
data class LayoutSize(
    val width: Float,
    val height: Float,
)

@Immutable
data class PanelPair<T>(
    val screen: T,
    val full: T,
) {
    operator fun get(panel: ViewPanel): T = if (panel == ViewPanel.Screen) screen else full
}

enum class ControlsShape {
    Row,
    Stack,
    Inline,
}

data class SlideLayoutInput(
    val width: Float,
    val height: Float,
    val ratio: Float,
    val weights: PanelWeights,
    val counter: Float,
    val header: (ViewPanel, Float) -> Float,
    val showNext: Boolean = true,
    val showNotes: Boolean = true,
)

@Immutable
data class SlideLayout(
    val info: ViewPanel,
    val panes: PanelPair<LayoutRect>,
    val frames: PanelPair<LayoutRect>,
    val infoBox: LayoutRect,
    val notesBox: LayoutRect,
    val next: LayoutSize,
    val beside: Boolean,
    val controls: ControlsShape,
    val showNext: Boolean,
) {
    val fits: Boolean
        get() =
            frames.screen.height >= LayoutSpec.MIN_FRAME &&
                frames.full.height >= LayoutSpec.MIN_FRAME &&
                (!showNext || next.height >= LayoutSpec.NEXT_MIN - HALF)

    private companion object {
        const val HALF = 0.5f
    }
}

object LayoutSpec {
    const val PANE_GAP = 12f
    const val SECTION_GAP = 12f
    const val NEXT_LABEL = 24f
    const val NEXT_MIN = 120f
    const val NOTES_LABEL = 28f
    const val NOTES_MIN = 122f
    const val CONTROLS_GAP = 8f
    const val ZOOM_BUTTON = 48f
    const val ZOOM_LEVEL = 64f
    const val MIN_FRAME = 80f
    const val ZOOM_ROW = ZOOM_BUTTON * 2 + ZOOM_LEVEL
    const val JOYSTICK = ZOOM_BUTTON * 3

    fun controls(shape: ControlsShape): LayoutSize =
        when (shape) {
            ControlsShape.Row -> LayoutSize(ZOOM_ROW + CONTROLS_GAP + JOYSTICK, JOYSTICK)
            ControlsShape.Stack -> LayoutSize(ZOOM_ROW, ZOOM_BUTTON + CONTROLS_GAP + JOYSTICK)
            ControlsShape.Inline -> LayoutSize(ZOOM_ROW + CONTROLS_GAP + ZOOM_BUTTON * 5, ZOOM_BUTTON)
        }
}

private data class Column(
    val x: Float,
    val width: Float,
)

private fun ViewPanel.other(): ViewPanel = if (this == ViewPanel.Screen) ViewPanel.Full else ViewPanel.Screen

private fun arrangement(
    width: Float,
    ratio: Float,
    showNext: Boolean,
): Pair<Boolean, ControlsShape> {
    val row = LayoutSpec.controls(ControlsShape.Row).width
    val stack = LayoutSpec.controls(ControlsShape.Stack).width
    val nextMinWidth = LayoutSpec.NEXT_MIN * ratio
    return when {
        showNext && width >= nextMinWidth + LayoutSpec.PANE_GAP + row -> true to ControlsShape.Row
        showNext && width >= nextMinWidth + LayoutSpec.PANE_GAP + stack -> true to ControlsShape.Stack
        width >= row -> false to ControlsShape.Row
        else -> false to ControlsShape.Stack
    }
}

fun slideLayout(input: SlideLayoutInput): SlideLayout {
    val ratio = input.ratio
    val weights = input.weights
    val info = if (weights.screen > weights.full) ViewPanel.Full else ViewPanel.Screen
    val notesPanel = info.other()
    val available = max(0f, input.width - LayoutSpec.PANE_GAP)
    val screenWidth = (available * weights.screen / (weights.screen + weights.full)).roundToInt().toFloat()
    val columns =
        PanelPair(Column(0f, screenWidth), Column(screenWidth + LayoutSpec.PANE_GAP, available - screenWidth))
    val headers =
        PanelPair(
            input.header(ViewPanel.Screen, columns.screen.width),
            input.header(ViewPanel.Full, columns.full.width),
        )
    val (beside, controls) = arrangement(columns[info].width, ratio, input.showNext)
    val controlsSize = LayoutSpec.controls(controls)
    val nextRow =
        when {
            !input.showNext -> controlsSize.height
            beside -> max(LayoutSpec.NEXT_MIN, controlsSize.height)
            else -> LayoutSpec.NEXT_MIN + LayoutSpec.CONTROLS_GAP + controlsSize.height
        }
    val nextLabel = if (input.showNext) LayoutSpec.NEXT_LABEL else 0f
    val reservedInfo =
        headers[info] + LayoutSpec.SECTION_GAP + input.counter + LayoutSpec.SECTION_GAP + nextLabel + nextRow
    val reservedNotes =
        headers[notesPanel] +
            if (input.showNotes) LayoutSpec.SECTION_GAP + LayoutSpec.NOTES_LABEL + LayoutSpec.NOTES_MIN else 0f

    fun fit(panel: ViewPanel): Float {
        val reserved = if (panel == info) reservedInfo else reservedNotes
        return max(0f, min(columns[panel].width / ratio, input.height - reserved))
    }
    val screenFit = fit(ViewPanel.Screen)
    val fullFit = fit(ViewPanel.Full)
    val heights =
        if (weights.screen == weights.full) {
            val shared = min(screenFit, fullFit)
            PanelPair(shared, shared)
        } else {
            PanelPair(screenFit, fullFit)
        }

    fun frame(panel: ViewPanel): LayoutRect {
        val column = columns[panel]
        val frameWidth = min(column.width, floor(heights[panel] * ratio))
        val frameHeight = floor(frameWidth / ratio)
        return LayoutRect(column.x + floor((column.width - frameWidth) / 2), headers[panel], frameWidth, frameHeight)
    }
    val frames = PanelPair(frame(ViewPanel.Screen), frame(ViewPanel.Full))
    val panes =
        PanelPair(
            LayoutRect(columns.screen.x, 0f, columns.screen.width, headers.screen + frames.screen.height),
            LayoutRect(columns.full.x, 0f, columns.full.width, headers.full + frames.full.height),
        )

    fun below(panel: ViewPanel): LayoutRect {
        val top = headers[panel] + frames[panel].height + LayoutSpec.SECTION_GAP
        return LayoutRect(columns[panel].x, top, columns[panel].width, max(0f, input.height - top))
    }
    val infoBox = below(info)
    val next =
        if (!input.showNext) {
            LayoutSize(0f, 0f)
        } else {
            val nextWidth = if (beside) infoBox.width - LayoutSpec.PANE_GAP - controlsSize.width else infoBox.width
            val room =
                infoBox.height - input.counter - LayoutSpec.SECTION_GAP - LayoutSpec.NEXT_LABEL -
                    if (beside) 0f else LayoutSpec.CONTROLS_GAP + controlsSize.height
            val nextHeight = max(0f, min(nextWidth / ratio, room))
            val thumbWidth = floor(nextHeight * ratio)
            LayoutSize(thumbWidth, floor(thumbWidth / ratio))
        }
    return SlideLayout(
        info = info,
        panes = panes,
        frames = frames,
        infoBox = infoBox,
        notesBox = below(notesPanel),
        next = next,
        beside = beside,
        controls = controls,
        showNext = input.showNext,
    )
}
