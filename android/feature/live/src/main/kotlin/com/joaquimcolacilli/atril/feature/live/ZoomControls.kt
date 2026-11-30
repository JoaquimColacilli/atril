package com.joaquimcolacilli.atril.feature.live

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import kotlinx.coroutines.delay

private val BUTTON = LayoutSpec.ZOOM_BUTTON.dp
private val LEVEL = LayoutSpec.ZOOM_LEVEL.dp
private val GAP = LayoutSpec.CONTROLS_GAP.dp
private val JOYSTICK = LayoutSpec.JOYSTICK.dp
private val INLINE_GAP = 6.dp
private const val HOLD_DELAY_MILLIS = 400L
private const val REPEAT_MILLIS = 140L
private const val DISABLED_ALPHA = 0.35f
private const val LEVEL_SP = 18

@Composable
internal fun ZoomControls(
    zoom: ZoomState,
    shape: ControlsShape,
    metrics: LiveMetrics,
    onZoom: (ZoomAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = LayoutSpec.controls(shape)
    when (shape) {
        ControlsShape.Row -> {
            Row(modifier.size(size.width.dp, size.height.dp), verticalAlignment = Alignment.CenterVertically) {
                ZoomSteps(zoom, metrics, onZoom)
                Spacer(Modifier.width(GAP))
                Joystick(zoom, onZoom)
            }
        }

        ControlsShape.Stack -> {
            Column(modifier.size(size.width.dp, size.height.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ZoomSteps(zoom, metrics, onZoom)
                Spacer(Modifier.height(GAP))
                Joystick(zoom, onZoom)
            }
        }

        ControlsShape.Inline -> {
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                ZoomSteps(zoom, metrics, onZoom)
                if (zoom.zoomed) {
                    Spacer(Modifier.width(GAP))
                    PanRow(zoom, onZoom)
                }
            }
        }
    }
}

@Composable
internal fun ZoomSteps(
    zoom: ZoomState,
    metrics: LiveMetrics,
    onZoom: (ZoomAction) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ZoomButton(stringResource(R.string.live_zoom_out), R.drawable.ic_zoom_out, zoom.zoomed, repeat = false) {
            onZoom(ZoomAction.Out)
        }
        Text(
            text = stringResource(R.string.live_zoom_level, zoomLevel(zoom.scale)),
            style = metrics.chip.copy(fontSize = controlTextSize(LEVEL_SP), fontWeight = FontWeight.Bold),
            color = AtrilTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(LEVEL).semantics { liveRegion = LiveRegionMode.Polite },
        )
        ZoomButton(stringResource(R.string.live_zoom_in), R.drawable.ic_zoom_in, zoom.canZoomIn, repeat = false) {
            onZoom(ZoomAction.In)
        }
    }
}

@Composable
internal fun PanRow(
    zoom: ZoomState,
    onZoom: (ZoomAction) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(INLINE_GAP)) {
        PanButton(PanDirection.Left, zoom, onZoom)
        PanButton(PanDirection.Up, zoom, onZoom)
        ResetButton(onZoom)
        PanButton(PanDirection.Down, zoom, onZoom)
        PanButton(PanDirection.Right, zoom, onZoom)
    }
}

@Composable
private fun Joystick(
    zoom: ZoomState,
    onZoom: (ZoomAction) -> Unit,
) {
    Box(Modifier.size(JOYSTICK)) {
        if (zoom.zoomed) {
            PanButton(PanDirection.Left, zoom, onZoom, Modifier.align(Alignment.CenterStart))
            PanButton(PanDirection.Up, zoom, onZoom, Modifier.align(Alignment.TopCenter))
            ResetButton(onZoom, Modifier.align(Alignment.Center))
            PanButton(PanDirection.Down, zoom, onZoom, Modifier.align(Alignment.BottomCenter))
            PanButton(PanDirection.Right, zoom, onZoom, Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun PanButton(
    direction: PanDirection,
    zoom: ZoomState,
    onZoom: (ZoomAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val (label, icon) =
        when (direction) {
            PanDirection.Up -> R.string.live_pan_up to R.drawable.ic_pan_up
            PanDirection.Down -> R.string.live_pan_down to R.drawable.ic_pan_down
            PanDirection.Left -> R.string.live_pan_left to R.drawable.ic_pan_left
            PanDirection.Right -> R.string.live_pan_right to R.drawable.ic_pan_right
        }
    ZoomButton(stringResource(label), icon, zoom.canPan(direction), repeat = true, modifier) {
        onZoom(ZoomAction.Pan(direction))
    }
}

@Composable
private fun ResetButton(
    onZoom: (ZoomAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    ZoomButton(
        stringResource(R.string.live_zoom_reset),
        R.drawable.ic_zoom_reset,
        enabled = true,
        repeat = false,
        modifier,
    ) {
        onZoom(ZoomAction.Reset)
    }
}

@Composable
private fun ZoomButton(
    label: String,
    icon: Int,
    enabled: Boolean,
    repeat: Boolean,
    modifier: Modifier = Modifier,
    onPress: () -> Unit,
) {
    val colors = AtrilTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val interaction = remember { MutableInteractionSource() }
    val press by rememberUpdatedState(onPress)
    val active by rememberUpdatedState(enabled)
    var repeated by remember { mutableStateOf(false) }
    if (repeat) {
        val pressed by interaction.collectIsPressedAsState()
        LaunchedEffect(pressed) {
            if (pressed) {
                repeated = false
                delay(HOLD_DELAY_MILLIS)
                while (active) {
                    repeated = true
                    press()
                    delay(REPEAT_MILLIS)
                }
            }
        }
        LaunchedEffect(enabled) {
            if (!enabled) repeated = false
        }
    }
    Box(
        modifier =
            modifier
                .size(BUTTON)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .pointerInput(Unit) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
                }.clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.outline, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                ) {
                    if (repeated) repeated = false else press()
                }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(24.dp),
        )
    }
}

internal fun zoomLevel(scale: Float): String =
    if (scale % 1f == 0f) scale.toInt().toString() else scale.toString().replace('.', ',')
