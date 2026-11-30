package com.joaquimcolacilli.atril.feature.live

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import com.joaquimcolacilli.atril.core.designsystem.StatusChip
import com.joaquimcolacilli.atril.core.designsystem.StatusDot
import com.joaquimcolacilli.atril.core.designsystem.Tone
import kotlin.math.min

internal val PANE_HEADER_MIN = 48.dp
private val COMPACT_PANE_BELOW = 360.dp
private val HEADER_GAP = 8.dp
private val LABEL_STACK_GAP = 4.dp
private val MODE_MIN = 48.dp
private val COMPACT_PADDING = 4.dp
private val FULL_PADDING = 12.dp
private val ICON_SIZE = 20.dp
private val ICON_GAP = 6.dp
private val DIVIDERS = 2.dp
private const val VIEW_ANIMATION_MILLIS = 200
private const val MODE_SP = 16
private const val COMPACT_MODE_SP = 13
private const val EXIT_SP = 20
private const val BAR_MODE_SP = 16
private const val MAX_CONTROL_FONT_SCALE = 1.3f

internal fun <T> viewAnimation(): TweenSpec<T> = tween(VIEW_ANIMATION_MILLIS, easing = LinearOutSlowInEasing)

@Composable
internal fun controlTextSize(sp: Int): TextUnit {
    val scale = LocalDensity.current.fontScale
    return (sp * min(scale, MAX_CONTROL_FONT_SCALE) / scale).sp
}

@Composable
internal fun cappedStyle(style: TextStyle): TextStyle {
    val scale = LocalDensity.current.fontScale
    val factor = min(scale, MAX_CONTROL_FONT_SCALE) / scale
    return style.copy(
        fontSize = style.fontSize * factor,
        lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * factor else style.lineHeight,
    )
}

@Immutable
internal data class PaneHeaderSizes(
    val screenLabel: Dp,
    val fullLabel: Dp,
    val labelHeight: Dp,
    val compactControl: Dp,
    val fullControl: Dp,
) {
    fun compact(width: Dp): Boolean = width < COMPACT_PANE_BELOW || width < fullControl

    fun height(
        panel: ViewPanel,
        width: Dp,
    ): Dp {
        val control = if (compact(width)) compactControl else fullControl
        val label = if (panel == ViewPanel.Screen) screenLabel else fullLabel
        return if (label + HEADER_GAP + control <= width) {
            PANE_HEADER_MIN
        } else {
            labelHeight * (if (label > width) 2 else 1) + LABEL_STACK_GAP + PANE_HEADER_MIN
        }
    }
}

@Composable
internal fun rememberPaneHeaderSizes(metrics: LiveMetrics): PaneHeaderSizes {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val screen = stringResource(R.string.live_label_screen)
    val full = stringResource(R.string.live_label_full)
    val even = stringResource(R.string.live_view_even)
    val large = stringResource(R.string.live_view_large)
    val expand = stringResource(R.string.live_view_expand)
    val compactStyle = metrics.chip.copy(fontSize = controlTextSize(COMPACT_MODE_SP))
    val fullStyle = metrics.chip.copy(fontSize = controlTextSize(MODE_SP))
    return remember(measurer, density, metrics, screen, full, even, large, expand, compactStyle, fullStyle) {
        with(density) {
            fun textWidth(
                value: String,
                style: TextStyle,
            ): Dp =
                measurer
                    .measure(value, style)
                    .size.width
                    .toDp()

            fun button(
                value: String?,
                style: TextStyle,
                padding: Dp,
                icon: Boolean,
            ): Dp {
                val text = if (value != null) textWidth(value, style) else 0.dp
                val glyph = if (icon) ICON_SIZE + (if (value != null) ICON_GAP else 0.dp) else 0.dp
                return maxOf(MODE_MIN, text + glyph + padding * 2)
            }
            val label = measurer.measure(screen, metrics.label)
            PaneHeaderSizes(
                screenLabel = label.size.width.toDp(),
                fullLabel = textWidth(full, metrics.label),
                labelHeight = label.size.height.toDp(),
                compactControl =
                    button(even, compactStyle, COMPACT_PADDING, icon = false) +
                        button(large, compactStyle, COMPACT_PADDING, icon = false) +
                        button(null, compactStyle, COMPACT_PADDING, icon = true) + DIVIDERS,
                fullControl =
                    button(even, fullStyle, FULL_PADDING, icon = false) +
                        button(large, fullStyle, FULL_PADDING, icon = false) +
                        button(expand, fullStyle, FULL_PADDING, icon = true) + DIVIDERS,
            )
        }
    }
}

@Composable
internal fun PaneHeader(
    panel: ViewPanel,
    metrics: LiveMetrics,
    marked: PanelSize?,
    compact: Boolean,
    onChoose: (ViewMode) -> Unit,
) {
    val label = stringResource(if (panel == ViewPanel.Screen) R.string.live_label_screen else R.string.live_label_full)
    HeaderRow(
        label = { Text(label, style = metrics.label, color = AtrilTheme.colors.textSecondary, maxLines = 2) },
        control = { ModeControl(marked, compact, metrics, onChoose) },
    )
}

@Composable
private fun HeaderRow(
    label: @Composable () -> Unit,
    control: @Composable () -> Unit,
    minHeight: Dp = PANE_HEADER_MIN,
) {
    Layout(contents = listOf(label, control)) { (labels, controls), constraints ->
        val width = constraints.maxWidth
        val controlPlaceable = controls.first().measure(Constraints(maxWidth = width))
        val rowHeight = maxOf(controlPlaceable.height, minHeight.roundToPx())
        val labelMeasurable = labels.first()
        val fits =
            labelMeasurable.maxIntrinsicWidth(rowHeight) + HEADER_GAP.roundToPx() + controlPlaceable.width <= width
        val labelPlaceable = labelMeasurable.measure(Constraints(maxWidth = width))
        if (fits) {
            layout(width, rowHeight) {
                labelPlaceable.placeRelative(0, (rowHeight - labelPlaceable.height) / 2)
                controlPlaceable.placeRelative(
                    width - controlPlaceable.width,
                    (rowHeight - controlPlaceable.height) / 2,
                )
            }
        } else {
            val top = labelPlaceable.height + LABEL_STACK_GAP.roundToPx()
            layout(width, top + controlPlaceable.height) {
                labelPlaceable.placeRelative(0, 0)
                controlPlaceable.placeRelative(width - controlPlaceable.width, top)
            }
        }
    }
}

@Composable
private fun ModeControl(
    marked: PanelSize?,
    compact: Boolean,
    metrics: LiveMetrics,
    onChoose: (ViewMode) -> Unit,
) {
    val colors = AtrilTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val style = metrics.chip.copy(fontSize = controlTextSize(if (compact) COMPACT_MODE_SP else MODE_SP))
    Row(
        Modifier
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline, shape),
    ) {
        ModeButton(
            text = stringResource(R.string.live_view_even),
            description = stringResource(R.string.live_view_even_label),
            selected = marked == PanelSize.Even,
            compact = compact,
            style = style,
        ) { onChoose(ViewMode.Even) }
        ModeDivider()
        ModeButton(
            text = stringResource(R.string.live_view_large),
            description = stringResource(R.string.live_view_large_label),
            selected = marked == PanelSize.Large,
            compact = compact,
            style = style,
        ) { onChoose(ViewMode.Large) }
        ModeDivider()
        ModeButton(
            text = if (compact) null else stringResource(R.string.live_view_expand),
            description = stringResource(R.string.live_view_expand_label),
            selected = null,
            compact = compact,
            style = style,
            icon = true,
        ) { onChoose(ViewMode.Expanded) }
    }
}

@Composable
private fun ModeDivider() {
    Box(Modifier.fillMaxHeight().width(1.dp).background(AtrilTheme.colors.outline))
}

@Composable
private fun ModeButton(
    text: String?,
    description: String,
    selected: Boolean?,
    compact: Boolean,
    style: TextStyle,
    icon: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = AtrilTheme.colors
    val active = selected == true
    val tint = if (active) colors.background else colors.textSecondary
    Row(
        modifier =
            Modifier
                .fillMaxHeight()
                .widthIn(min = MODE_MIN)
                .heightIn(min = MODE_MIN)
                .background(if (active) colors.brand else Color.Transparent)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = description
                    if (selected != null) this.selected = active
                }.padding(horizontal = if (compact) COMPACT_PADDING else FULL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon) {
            Icon(
                painterResource(R.drawable.ic_expand),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        if (text != null) {
            if (icon) Spacer(Modifier.width(ICON_GAP))
            Text(text, style = style, color = tint, maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpandedView(
    slide: SlideContent,
    tone: Tone,
    notice: String?,
    metrics: LiveMetrics,
    insets: WindowInsets,
    zoom: ZoomState,
    onZoom: (ZoomAction) -> Unit,
    onChoose: (ViewMode) -> Unit,
    onExit: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = AtrilTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .windowInsetsPadding(insets),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = metrics.margin, vertical = 8.dp)) {
            HeaderRow(
                label = { ExpandedStatus(slide, tone, notice, metrics) },
                control = { ExpandedActions(metrics, zoom, onZoom, onChoose, onExit) },
                minHeight = 56.dp,
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            var width = maxWidth
            var height = width / slide.aspectRatio
            if (height > maxHeight) {
                height = maxHeight
                width = height * slide.aspectRatio
            }
            Box(Modifier.size(width, height)) { content() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedStatus(
    slide: SlideContent,
    tone: Tone,
    notice: String?,
    metrics: LiveMetrics,
) {
    val colors = AtrilTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusDot(tone, Modifier.align(Alignment.CenterVertically))
        Text(
            text = expandedStatus(slide),
            style = metrics.counter,
            color = colors.textPrimary,
            modifier =
                Modifier
                    .align(
                        Alignment.CenterVertically,
                    ).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (notice != null) {
            StatusChip(notice, Tone.Warning, Modifier.align(Alignment.CenterVertically), metrics.chip)
        }
        if (slide.paused) {
            StatusChip(
                stringResource(R.string.live_paused),
                Tone.Warning,
                Modifier.align(Alignment.CenterVertically),
                metrics.chip,
            )
        }
        if (slide.powerPointBusy) {
            StatusChip(
                stringResource(R.string.live_busy),
                Tone.Warning,
                Modifier.align(Alignment.CenterVertically),
                metrics.chip,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedActions(
    metrics: LiveMetrics,
    zoom: ZoomState,
    onZoom: (ZoomAction) -> Unit,
    onChoose: (ViewMode) -> Unit,
    onExit: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ZoomSteps(zoom, metrics, onZoom)
        if (zoom.zoomed) PanRow(zoom, onZoom)
        ModeActions(metrics, onChoose, onExit)
    }
}

@Composable
private fun ModeActions(
    metrics: LiveMetrics,
    onChoose: (ViewMode) -> Unit,
    onExit: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BarButton(
            stringResource(R.string.live_view_even),
            stringResource(R.string.live_view_even_label),
            primary = false,
            metrics,
        ) {
            onChoose(ViewMode.Even)
        }
        Spacer(Modifier.width(8.dp))
        BarButton(
            stringResource(R.string.live_view_large),
            stringResource(R.string.live_view_large_label),
            primary = false,
            metrics,
        ) {
            onChoose(ViewMode.Large)
        }
        Spacer(Modifier.width(8.dp))
        BarButton(
            stringResource(R.string.live_view_exit),
            stringResource(R.string.live_view_exit_label),
            primary = true,
            metrics,
            onExit,
        )
    }
}

@Composable
private fun expandedStatus(slide: SlideContent): String {
    val position = slide.position
    val count =
        if (position != null) {
            stringResource(R.string.live_counter_short, position, slide.total)
        } else {
            stringResource(R.string.live_hidden)
        }
    if (slide.clicksRemaining == 0 || slide.ended != null) return count
    val clicks = pluralStringResource(R.plurals.live_clicks, slide.clicksRemaining, slide.clicksRemaining)
    return stringResource(R.string.live_view_status, count, clicks)
}

@Composable
private fun BarButton(
    text: String,
    description: String,
    primary: Boolean,
    metrics: LiveMetrics,
    onClick: () -> Unit,
) {
    val colors = AtrilTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val style =
        metrics.chip.copy(
            fontSize = controlTextSize(if (primary) EXIT_SP else BAR_MODE_SP),
            fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
        )
    Box(
        modifier =
            Modifier
                .heightIn(min = if (primary) 56.dp else 52.dp)
                .widthIn(min = if (primary) 104.dp else 56.dp)
                .clip(shape)
                .background(if (primary) colors.brand else colors.surface)
                .border(1.dp, if (primary) colors.brand else colors.outline, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(horizontal = if (primary) 20.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = style,
            color = if (primary) colors.background else colors.textPrimary,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
