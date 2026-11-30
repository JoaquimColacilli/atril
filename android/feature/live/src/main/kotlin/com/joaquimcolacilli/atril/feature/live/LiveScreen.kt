package com.joaquimcolacilli.atril.feature.live

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.designsystem.AtkinsonHyperlegibleNext
import com.joaquimcolacilli.atril.core.designsystem.AtrilGlyph
import com.joaquimcolacilli.atril.core.designsystem.AtrilPrimaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilSecondaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import com.joaquimcolacilli.atril.core.designsystem.MessageScreen
import com.joaquimcolacilli.atril.core.designsystem.StatusChip
import com.joaquimcolacilli.atril.core.designsystem.StatusDot
import com.joaquimcolacilli.atril.core.designsystem.Tone
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.min
import com.joaquimcolacilli.atril.core.designsystem.R as DesignR

@Immutable
data class LiveActions(
    val onReconnect: () -> Unit,
    val onScanQr: () -> Unit,
    val onEnterAddress: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onToggleNext: () -> Unit,
    val onToggleNotes: () -> Unit,
    val onUnpair: () -> Unit,
    val onChooseView: (ViewPanel, ViewMode) -> Unit,
    val onExitExpanded: () -> Unit,
)

@Immutable
data class LiveClock(
    val nowMillis: () -> Long,
    val ticking: Boolean,
)

val LocalLiveClock = staticCompositionLocalOf { LiveClock(System::currentTimeMillis, ticking = true) }

@Composable
fun LiveScreen(
    state: LiveUiState,
    settings: LiveSettings,
    actions: LiveActions,
    modifier: Modifier = Modifier,
    controlsVisible: Boolean = false,
    view: ViewState = ViewState.Default,
) {
    BoxWithConstraints(modifier.fillMaxSize().background(AtrilTheme.colors.background)) {
        val metrics =
            if (min(maxWidth.value, maxHeight.value) >=
                TABLET_MIN_DP
            ) {
                LiveMetrics.Tablet
            } else {
                LiveMetrics.Phone
            }
        val wide = maxWidth.value >= MEDIUM_MIN_DP && maxWidth > maxHeight
        val short = maxHeight.value < SHORT_MAX_DP
        when (state) {
            LiveUiState.Loading -> {}

            is LiveUiState.Connecting -> {
                MessageScreen(
                    title = stringResource(R.string.live_connecting, state.hostName),
                    top = { AtrilGlyph(size = 48.dp) },
                ) {
                    AtrilSecondaryButton(
                        stringResource(R.string.live_unpair),
                        actions.onUnpair,
                        Modifier.fillMaxWidth(),
                    )
                }
            }

            is LiveUiState.NotFound -> {
                MessageScreen(
                    title = stringResource(R.string.live_not_found_title, state.hostName),
                    body = stringResource(R.string.live_not_found_body),
                    top = { StatusDot(Tone.Danger, size = 16.dp) },
                ) {
                    AtrilPrimaryButton(
                        stringResource(R.string.action_scan_qr),
                        actions.onScanQr,
                        Modifier.fillMaxWidth(),
                    )
                    AtrilSecondaryButton(
                        stringResource(R.string.action_enter_address),
                        actions.onEnterAddress,
                        Modifier.fillMaxWidth(),
                    )
                    AtrilSecondaryButton(
                        stringResource(R.string.live_unpair),
                        actions.onUnpair,
                        Modifier.fillMaxWidth(),
                    )
                    AtrilSecondaryButton(
                        stringResource(R.string.action_settings),
                        actions.onOpenSettings,
                        Modifier.fillMaxWidth(),
                    )
                }
            }

            is LiveUiState.HostReinstalled -> {
                MessageScreen(
                    title = stringResource(R.string.live_reinstalled),
                    top = { StatusDot(Tone.Warning, size = 16.dp) },
                ) {
                    AtrilPrimaryButton(
                        stringResource(R.string.action_reconnect),
                        actions.onReconnect,
                        Modifier.fillMaxWidth(),
                    )
                }
            }

            is LiveUiState.Incompatible -> {
                val title = if (state.updateHost) R.string.live_incompatible_host else R.string.live_incompatible_app
                MessageScreen(title = stringResource(title), top = { StatusDot(Tone.Warning, size = 16.dp) })
            }

            is LiveUiState.Unpaired -> {
                MessageScreen(title = stringResource(R.string.live_unpaired, state.hostName), top = {
                    StatusDot(Tone.Danger, size = 16.dp)
                }) {
                    AtrilPrimaryButton(
                        stringResource(R.string.action_reconnect),
                        actions.onReconnect,
                        Modifier.fillMaxWidth(),
                    )
                }
            }

            is LiveUiState.Waiting -> {
                LiveControls(metrics, settings, actions, controlsVisible) {
                    Waiting(state, metrics, actions)
                }
            }

            is LiveUiState.Slides -> {
                LiveControls(metrics, settings, actions, controlsVisible, enabled = view.expandedPanel == null) {
                    Slides(state, settings, metrics, wide, short, actions, view)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun liveInsets(): WindowInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

@Composable
private fun Waiting(
    state: LiveUiState.Waiting,
    metrics: LiveMetrics,
    actions: LiveActions,
) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(liveInsets())) {
        TopBarRow(state.bar, metrics, actions.onReconnect)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(metrics.margin),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AtrilGlyph(size = if (state.reason == WaitReason.PowerPoint) 120.dp else 72.dp)
            Spacer(Modifier.height(24.dp))
            val text =
                if (state.reason ==
                    WaitReason.PowerPoint
                ) {
                    R.string.live_waiting_powerpoint
                } else {
                    R.string.live_waiting_show
                }
            Text(
                stringResource(text),
                style = metrics.notice,
                color = AtrilTheme.colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            if (state.title != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    state.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AtrilTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Slides(
    state: LiveUiState.Slides,
    settings: LiveSettings,
    metrics: LiveMetrics,
    wide: Boolean,
    short: Boolean,
    actions: LiveActions,
    view: ViewState,
) {
    val slide = state.slide
    val connection = state.bar.connection
    val upcoming = slide.next
    if (upcoming is NextContent.Slide &&
        upcoming.image != null
    ) {
        LocalSlideImages.current.prefetch(state.source, upcoming.image)
    }
    var zoom by remember { mutableStateOf(ZoomState.None) }
    LaunchedEffect(slide.index) { zoom = zoom.slideChanged() }
    val onZoom: (ZoomAction) -> Unit = remember { { action -> zoom = zoom.apply(action) } }
    val dim = paneDim(slide, connection)
    val screenBody = remember { movableContentOf { pane: PaneBody -> PaneContent(pane) } }
    val fullBody = remember { movableContentOf { pane: PaneBody -> PaneContent(pane) } }
    val screenPane =
        PaneBody(ViewPanel.Screen, slide, state.source, metrics, dim, zoomFor(ViewPanel.Screen, view, zoom))
    val fullPane = PaneBody(ViewPanel.Full, slide, state.source, metrics, dim, zoomFor(ViewPanel.Full, view, zoom))
    val expanded = view.expandedPanel
    val board =
        Board(
            slide = slide,
            source = state.source,
            settings = settings,
            metrics = metrics,
            connection = connection,
            notes = notesSize(metrics, settings.notesSizeSp),
            view = view,
            zoom = zoom,
            onZoom = onZoom,
            onChoose = actions.onChooseView,
            screen = { if (expanded != ViewPanel.Screen) screenBody(screenPane) },
            full = { if (expanded != ViewPanel.Full) fullBody(fullPane) },
        )
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(liveInsets())
                .then(if (expanded != null) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            TopBarRow(state.bar, metrics, actions.onReconnect)
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = metrics.margin, end = metrics.margin, bottom = metrics.margin),
            ) {
                val sizes = rememberPaneHeaderSizes(metrics)
                val estimate = rememberCounterEstimate(metrics)
                var counter by remember(metrics) { mutableStateOf<Float?>(null) }
                val input =
                    SlideLayoutInput(
                        width = maxWidth.value,
                        height = maxHeight.value,
                        ratio = slide.aspectRatio,
                        weights = view.weights(),
                        counter = estimate,
                        header = { panel, width -> (sizes.height(panel, width.dp) + PANE_LABEL_GAP).value },
                        showNext = settings.showNext,
                        showNotes = settings.showNotes,
                    )
                if (metrics == LiveMetrics.Tablet && slideLayout(input).fits) {
                    FitSlides(board, slideLayout(input.copy(counter = counter ?: estimate)), sizes) { counter = it }
                } else {
                    ScrollSlides(board, maxHeight, wide, short)
                }
            }
        }
        if (expanded != null) {
            ExpandedView(
                slide = slide,
                tone = connectionTone(connection),
                notice = expandedNotice(state.bar),
                metrics = metrics,
                insets = liveInsets(),
                zoom = zoom,
                onZoom = onZoom,
                onChoose = { mode -> actions.onChooseView(expanded, mode) },
                onExit = actions.onExitExpanded,
            ) {
                if (expanded == ViewPanel.Screen) screenBody(screenPane) else fullBody(fullPane)
            }
        }
    }
}

private class Board(
    val slide: SlideContent,
    val source: SlideSource,
    val settings: LiveSettings,
    val metrics: LiveMetrics,
    val connection: Connection,
    val notes: TextUnit,
    val view: ViewState,
    val zoom: ZoomState,
    val onZoom: (ZoomAction) -> Unit,
    val onChoose: (ViewPanel, ViewMode) -> Unit,
    val screen: @Composable () -> Unit,
    val full: @Composable () -> Unit,
) {
    fun body(panel: ViewPanel): @Composable () -> Unit = if (panel == ViewPanel.Screen) screen else full
}

private fun zoomFor(
    panel: ViewPanel,
    view: ViewState,
    zoom: ZoomState,
): ZoomState = if (view.panel == panel) zoom else ZoomState.None

@Composable
private fun FitSlides(
    board: Board,
    layout: SlideLayout,
    sizes: PaneHeaderSizes,
    onCounter: (Float) -> Unit,
) {
    val metrics = board.metrics
    val panes = PanelPair(animatedRect(layout.panes.screen), animatedRect(layout.panes.full))
    val frames = PanelPair(animatedRect(layout.frames.screen), animatedRect(layout.frames.full))
    val info = animatedRect(layout.infoBox)
    val notes = animatedRect(layout.notesBox)
    val next = animatedRect(LayoutRect(0f, 0f, layout.next.width, layout.next.height))
    val density = LocalDensity.current
    val fullCounter = rememberFits(counterText(board.slide, full = true), metrics.counter, layout.infoBox.width)
    Box(Modifier.fillMaxSize()) {
        for (panel in ViewPanel.entries) {
            Box(Modifier.placeAt(panes[panel], fixedHeight = false)) {
                PaneHeader(
                    panel,
                    metrics,
                    board.view.marked(panel),
                    compact = sizes.compact(layout.panes[panel].width.dp),
                    onChoose = { board.onChoose(panel, it) },
                )
            }
            SlideFrame(metrics, Modifier.placeAt(frames[panel])) { board.body(panel)() }
        }
        Column(Modifier.placeAt(info)) {
            CounterBlock(
                board.slide,
                board.connection,
                metrics,
                fullCounter,
                Modifier.onSizeChanged { onCounter(with(density) { it.height.toDp().value }) },
            )
            Spacer(Modifier.height(LayoutSpec.SECTION_GAP.dp))
            InfoRow(board, layout, next)
        }
        if (board.settings.showNotes) {
            Column(Modifier.placeAt(notes)) {
                Box(Modifier.height(LayoutSpec.NOTES_LABEL.dp)) { SectionLabel(R.string.live_label_notes, metrics) }
                Notes(board.slide, board.notes, Modifier.weight(1f), AtrilTheme.colors.background)
            }
        }
    }
}

@Composable
private fun InfoRow(
    board: Board,
    layout: SlideLayout,
    next: State<Rect>,
) {
    val controls = @Composable { ZoomControls(board.zoom, layout.controls, board.metrics, board.onZoom) }
    if (!board.settings.showNext) {
        controls()
        return
    }
    val thumbnail =
        @Composable {
            Column {
                Box(Modifier.height(LayoutSpec.NEXT_LABEL.dp)) { SectionLabel(R.string.live_label_next, board.metrics) }
                NextSlide(board.slide.next, board.slide.aspectRatio, board.source, board.metrics, Modifier.sizeOf(next))
            }
        }
    if (layout.beside) {
        Row {
            thumbnail()
            Spacer(Modifier.width(LayoutSpec.PANE_GAP.dp))
            Column {
                Spacer(Modifier.height(LayoutSpec.NEXT_LABEL.dp))
                controls()
            }
        }
    } else {
        Column {
            thumbnail()
            Spacer(Modifier.height(LayoutSpec.CONTROLS_GAP.dp))
            controls()
        }
    }
}

@Composable
private fun ScrollSlides(
    board: Board,
    viewport: Dp,
    wide: Boolean,
    short: Boolean,
) {
    val metrics = board.metrics
    val pairFraction by animateFloatAsState(
        pairFraction(short, board.view.settled.size),
        viewAnimation(),
        label = "pairFraction",
    )
    Layout(
        contents =
            listOf(
                {
                    Column(Modifier.fillMaxWidth()) {
                        SlidePair(
                            slide = board.slide,
                            metrics = metrics,
                            limit = viewport * pairFraction,
                            view = board.view,
                            onChoose = board.onChoose,
                            screen = board.screen,
                            full = board.full,
                        )
                        Spacer(Modifier.height(if (wide) 12.dp else 8.dp))
                        CounterRow(board.slide, board.connection, metrics, full = wide)
                        Spacer(Modifier.height(12.dp))
                    }
                },
                { PhoneNextRow(board) },
                {
                    if (board.settings.showNotes) {
                        Column {
                            SectionLabel(R.string.live_label_notes, metrics)
                            Spacer(Modifier.height(8.dp))
                            Notes(board.slide, board.notes, Modifier.weight(1f), AtrilTheme.colors.background)
                        }
                    }
                },
            ),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) { (top, side, notes), constraints ->
        val width = constraints.maxWidth
        val gap = PHONE_NOTES_GAP.roundToPx()
        val upper = top.first().measure(Constraints(maxWidth = width))
        val beside = wide && notes.isNotEmpty()
        val sideWidth = if (beside) (width - gap) / 2 else width
        val lower = side.first().measure(Constraints(maxWidth = sideWidth))
        val notesTop = if (beside) upper.height else upper.height + lower.height + gap
        val notesHeight =
            maxOf(PHONE_NOTES_MIN.roundToPx(), viewport.roundToPx() - notesTop, if (beside) lower.height else 0)
        val text =
            notes.firstOrNull()?.measure(
                Constraints.fixed(if (beside) width - sideWidth - gap else width, notesHeight),
            )
        val height = if (text == null) upper.height + lower.height else notesTop + notesHeight
        layout(width, maxOf(height, constraints.minHeight)) {
            upper.place(0, 0)
            lower.place(0, upper.height)
            text?.place(if (beside) sideWidth + gap else 0, notesTop)
        }
    }
}

@Composable
private fun PhoneNextRow(board: Board) {
    val metrics = board.metrics
    val ratio = board.slide.aspectRatio
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = LayoutSpec.controls(ControlsShape.Stack).width.dp
        val row = LayoutSpec.controls(ControlsShape.Row).width.dp
        val beside = maxWidth - stack - LayoutSpec.PANE_GAP.dp >= PHONE_NEXT_MIN * ratio
        val alone = if (maxWidth >= row) ControlsShape.Row else ControlsShape.Stack
        val thumbnail =
            @Composable { modifier: Modifier ->
                Column(modifier) {
                    Box(Modifier.height(LayoutSpec.NEXT_LABEL.dp)) { SectionLabel(R.string.live_label_next, metrics) }
                    NextSlide(
                        board.slide.next,
                        ratio,
                        board.source,
                        metrics,
                        Modifier.widthIn(max = PHONE_NEXT_MAX * ratio).fillMaxWidth(),
                    )
                }
            }
        when {
            !board.settings.showNext -> {
                ZoomControls(board.zoom, alone, metrics, board.onZoom)
            }

            beside -> {
                Row(Modifier.fillMaxWidth()) {
                    thumbnail(Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(LayoutSpec.PANE_GAP.dp))
                    ZoomControls(board.zoom, ControlsShape.Stack, metrics, board.onZoom)
                }
            }

            else -> {
                Column(Modifier.fillMaxWidth()) {
                    thumbnail(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(LayoutSpec.CONTROLS_GAP.dp))
                    ZoomControls(board.zoom, alone, metrics, board.onZoom)
                }
            }
        }
    }
}

@Composable
private fun animatedRect(target: LayoutRect): State<Rect> =
    animateRectAsState(Rect(target.x, target.y, target.right, target.bottom), viewAnimation(), label = "layout")

private fun Modifier.placeAt(
    rect: State<Rect>,
    fixedHeight: Boolean = true,
): Modifier =
    layout { measurable, constraints ->
        val box = rect.value
        val width =
            box.width.dp
                .roundToPx()
                .coerceAtLeast(0)
        val child =
            if (fixedHeight) {
                Constraints.fixed(
                    width,
                    box.height.dp
                        .roundToPx()
                        .coerceAtLeast(0),
                )
            } else {
                Constraints(minWidth = width, maxWidth = width)
            }
        val placeable = measurable.measure(child)
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(box.left.dp.roundToPx(), box.top.dp.roundToPx())
        }
    }

private fun Modifier.sizeOf(rect: State<Rect>): Modifier =
    layout { measurable, _ ->
        val box = rect.value
        val placeable =
            measurable.measure(
                Constraints.fixed(
                    box.width.dp
                        .roundToPx()
                        .coerceAtLeast(0),
                    box.height.dp
                        .roundToPx()
                        .coerceAtLeast(0),
                ),
            )
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

@Composable
private fun rememberCounterEstimate(metrics: LiveMetrics): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, density, metrics) {
        with(density) {
            (measurer.measure(SAMPLE, metrics.counter).size.height + measurer.measure(SAMPLE, metrics.chip).size.height)
                .toDp()
                .value
        }
    }
}

@Composable
private fun rememberFits(
    text: String,
    style: TextStyle,
    width: Float,
): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, density, text, style, width) {
        with(density) {
            measurer
                .measure(text, style, maxLines = 1, softWrap = false)
                .size.width
                .toDp()
                .value <= width
        }
    }
}

@Immutable
private data class PaneBody(
    val panel: ViewPanel,
    val slide: SlideContent,
    val source: SlideSource,
    val metrics: LiveMetrics,
    val dim: Float,
    val zoom: ZoomState,
)

@Composable
private fun PaneContent(pane: PaneBody) {
    val scale by animateFloatAsState(pane.zoom.scale, zoomAnimation(), label = "zoomScale")
    val x by animateFloatAsState(pane.zoom.x, zoomAnimation(), label = "zoomX")
    val y by animateFloatAsState(pane.zoom.y, zoomAnimation(), label = "zoomY")
    val zoomed: GraphicsLayerScope.() -> Unit = {
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = scale
        scaleY = scale
        translationX = (CENTER - x * scale) * size.width
        translationY = (CENTER - y * scale) * size.height
    }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        when (pane.panel) {
            ViewPanel.Screen -> LiveContent(pane.slide, pane.source, pane.metrics, pane.dim, zoomed)
            ViewPanel.Full -> FullContent(pane.slide, pane.source, pane.metrics, pane.dim, zoomed)
        }
    }
}

private fun zoomAnimation(): TweenSpec<Float> = tween(ZOOM_ANIMATION_MILLIS, easing = FastOutSlowInEasing)

private fun paneDim(
    slide: SlideContent,
    connection: Connection,
): Float {
    val disconnected =
        (connection is Connection.Reconnecting && connection.notice != null) || connection == Connection.Unpaired
    return if (slide.ended != null || disconnected) DISCONNECTED_DIM else 1f
}

private fun pairFraction(
    short: Boolean,
    size: PanelSize,
): Float =
    when {
        size == PanelSize.Large && short -> SHORT_LARGE_PAIR_FRACTION
        size == PanelSize.Large -> LARGE_PAIR_FRACTION
        short -> SHORT_PAIR_FRACTION
        else -> PAIR_FRACTION
    }

private fun connectionTone(connection: Connection): Tone =
    when (connection) {
        Connection.Live -> Tone.Live
        Connection.Unstable, is Connection.Reconnecting -> Tone.Warning
        Connection.Unpaired -> Tone.Danger
    }

@Composable
private fun expandedNotice(bar: TopBar): String? {
    val connection = bar.connection
    return when {
        connection is Connection.Reconnecting && connection.notice == ReconnectNotice.Trying -> {
            stringResource(R.string.live_reconnecting)
        }

        connection is Connection.Reconnecting && connection.notice == ReconnectNotice.StillTrying -> {
            stringResource(R.string.live_reconnecting_long)
        }

        connection == Connection.Unpaired -> {
            stringResource(R.string.live_unpaired, bar.hostName)
        }

        connection == Connection.Unstable -> {
            stringResource(R.string.live_unstable)
        }

        else -> {
            null
        }
    }
}

@Composable
private fun notesSize(
    metrics: LiveMetrics,
    ownSp: Int?,
): TextUnit {
    val fontScale = LocalDensity.current.fontScale
    val own = metrics.clampNotes(ownSp)
    val effective = min(own * fontScale, LiveMetrics.NOTES_EFFECTIVE_MAX_SP.toFloat())
    return (effective / fontScale).sp
}

@Composable
private fun TopBarRow(
    bar: TopBar,
    metrics: LiveMetrics,
    onReconnect: () -> Unit,
) {
    val colors = AtrilTheme.colors
    val connection = bar.connection
    val banner =
        when {
            connection is Connection.Reconnecting && connection.notice == ReconnectNotice.Trying -> {
                stringResource(
                    R.string.live_reconnecting,
                )
            }

            connection is Connection.Reconnecting && connection.notice == ReconnectNotice.StillTrying -> {
                stringResource(
                    R.string.live_reconnecting_long,
                )
            }

            connection == Connection.Unpaired -> {
                stringResource(R.string.live_unpaired, bar.hostName)
            }

            else -> {
                null
            }
        }
    val tone =
        when (connection) {
            Connection.Live -> Tone.Live
            Connection.Unstable, is Connection.Reconnecting -> Tone.Warning
            Connection.Unpaired -> Tone.Danger
        }
    val tablet = metrics == LiveMetrics.Tablet
    val nameStyle = if (tablet) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(if (tablet) 72.dp else 60.dp)
                .background(if (banner != null) colors.surfaceRaised else colors.background)
                .padding(horizontal = metrics.margin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            StatusDot(tone, size = 12.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = banner ?: bar.hostName,
                style = nameStyle,
                color = if (banner != null) colors.textPrimary else colors.textSecondary,
                maxLines = if (banner != null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (banner != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
            )
        }
        if (connection == Connection.Unpaired) {
            Spacer(Modifier.width(12.dp))
            AtrilPrimaryButton(stringResource(R.string.action_reconnect), onReconnect)
        } else {
            val now = rememberNow()
            Spacer(Modifier.width(12.dp))
            Text(clockText(now), style = metrics.clock, color = colors.textPrimary)
            Box(Modifier.weight(if (banner != null) 0.6f else 1f), contentAlignment = Alignment.CenterEnd) {
                val started = bar.startedAtHostMillis
                if (started != null) {
                    val elapsed = formatElapsed(now + bar.clockOffsetMillis - started)
                    val description = stringResource(R.string.live_elapsed, elapsed)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
                    ) {
                        Icon(
                            painterResource(DesignR.drawable.ic_timer),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(if (tablet) 24.dp else 20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(elapsed, style = metrics.clock, color = colors.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberNow(): Long {
    val clock = LocalLiveClock.current
    val now by produceState(clock.nowMillis(), clock) {
        if (clock.ticking) {
            while (true) {
                delay(TICK_MILLIS - value % TICK_MILLIS)
                value = clock.nowMillis()
            }
        }
    }
    return now
}

@Composable
private fun clockText(now: Long): String {
    val context = LocalContext.current
    val format =
        remember(context) {
            android.text.format.DateFormat
                .getTimeFormat(context)
        }
    return format.format(Date(now))
}

@Composable
private fun SlidePair(
    slide: SlideContent,
    metrics: LiveMetrics,
    limit: Dp,
    view: ViewState,
    onChoose: (ViewPanel, ViewMode) -> Unit,
    screen: @Composable () -> Unit,
    full: @Composable () -> Unit,
) {
    val target = view.weights()
    val screenWeight by animateFloatAsState(target.screen, viewAnimation(), label = "screenWeight")
    val fullWeight by animateFloatAsState(target.full, viewAnimation(), label = "fullWeight")
    val sizes = rememberPaneHeaderSizes(metrics)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = maxWidth - PANE_GAP
        val smallest = minOf(sizes.compactControl, available / 2)
        val baseScreen =
            (available * (screenWeight / (screenWeight + fullWeight))).coerceIn(
                smallest,
                available - smallest,
            )
        val (screenWidth, fullWidth) =
            fitPair(baseScreen, available - baseScreen, slide.aspectRatio, limit, smallest) { screenPane, fullPane ->
                maxOf(sizes.height(ViewPanel.Screen, screenPane), sizes.height(ViewPanel.Full, fullPane)) +
                    PANE_LABEL_GAP
            }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PANE_GAP, Alignment.CenterHorizontally),
        ) {
            Pane(
                ViewPanel.Screen,
                screenWidth,
                slide.aspectRatio,
                metrics,
                sizes.compact(
                    screenWidth,
                ),
                view.marked(ViewPanel.Screen),
                {
                    onChoose(ViewPanel.Screen, it)
                },
                screen,
            )
            Pane(
                ViewPanel.Full,
                fullWidth,
                slide.aspectRatio,
                metrics,
                sizes.compact(
                    fullWidth,
                ),
                view.marked(ViewPanel.Full),
                {
                    onChoose(ViewPanel.Full, it)
                },
                full,
            )
        }
    }
}

private fun fitPair(
    screen: Dp,
    full: Dp,
    aspectRatio: Float,
    limit: Dp,
    smallest: Dp,
    header: (Dp, Dp) -> Dp,
): Pair<Dp, Dp> {
    var fitted = screen to full
    repeat(2) {
        val needed = header(fitted.first, fitted.second)
        val tallest = maxOf(screen, full) / aspectRatio
        fitted =
            if (tallest <= 0.dp || tallest + needed <= limit) {
                screen to full
            } else {
                val scale = ((limit - needed) / tallest).coerceIn(0f, 1f)
                (screen * scale).coerceAtLeast(smallest) to (full * scale).coerceAtLeast(smallest)
            }
    }
    return fitted
}

@Composable
private fun Pane(
    panel: ViewPanel,
    width: Dp,
    aspectRatio: Float,
    metrics: LiveMetrics,
    compact: Boolean,
    marked: PanelSize?,
    onChoose: (ViewMode) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.width(width)) {
        PaneHeader(panel, metrics, marked, compact = compact, onChoose = onChoose)
        Spacer(Modifier.height(PANE_LABEL_GAP))
        SlideFrame(metrics, Modifier.size(width, width / aspectRatio)) { content() }
    }
}

@Composable
private fun BoxScope.LiveContent(
    slide: SlideContent,
    source: SlideSource,
    metrics: LiveMetrics,
    dim: Float,
    zoomed: GraphicsLayerScope.() -> Unit,
) {
    when (val live = slide.live) {
        is LiveView.Capture -> {
            LiveImage(source, live.path, Modifier.fillMaxSize().alpha(dim).graphicsLayer(zoomed))
        }

        LiveView.Black -> {
            Box(Modifier.fillMaxSize().background(Color.Black))
            PaneNotice(R.string.live_black, metrics, plain = false)
        }

        LiveView.White -> {
            Box(Modifier.fillMaxSize().background(Color.White))
            PaneNotice(R.string.live_white, metrics, plain = false)
        }

        LiveView.Unavailable -> {
            when (slide.ended) {
                EndReason.ShowEnded -> PaneNotice(R.string.live_ended, metrics, plain = false)
                EndReason.PowerPointClosed -> PaneNotice(R.string.live_powerpoint_closed, metrics, plain = false)
                null -> PaneNotice(R.string.live_no_screen, metrics, plain = true)
            }
        }
    }
}

@Composable
private fun BoxScope.PaneNotice(
    text: Int,
    metrics: LiveMetrics,
    plain: Boolean,
) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text = stringResource(text),
        style = metrics.chip,
        color = if (plain) AtrilTheme.colors.textSecondary else AtrilTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .align(Alignment.Center)
                .padding(8.dp)
                .then(
                    if (plain) {
                        Modifier
                    } else {
                        Modifier
                            .background(AtrilTheme.colors.surfaceRaised, shape)
                            .border(1.dp, AtrilTheme.colors.outline, shape)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    },
                ),
    )
}

@Composable
private fun FullContent(
    slide: SlideContent,
    source: SlideSource,
    metrics: LiveMetrics,
    dim: Float,
    zoomed: GraphicsLayerScope.() -> Unit,
) {
    Crossfade(
        targetState = slide.index to slide.image,
        animationSpec = tween(SLIDE_FADE_MILLIS, easing = FastOutSlowInEasing),
        label = "slide",
    ) { (index, image) ->
        SlideImage(source, image, Modifier.fillMaxSize().alpha(dim), Modifier.graphicsLayer(zoomed)) {
            Column(
                modifier = Modifier.fillMaxSize().background(AtrilTheme.colors.surface),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$index", style = metrics.chip, color = AtrilTheme.colors.textPrimary)
                Text(
                    stringResource(R.string.live_image_pending),
                    style = metrics.chip,
                    color = AtrilTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LiveImage(
    source: SlideSource,
    path: String,
    modifier: Modifier,
) {
    val images = LocalSlideImages.current
    var shown by remember { mutableStateOf<String?>(null) }
    Box(modifier) {
        Crossfade(
            targetState = shown,
            animationSpec = tween(SLIDE_FADE_MILLIS, easing = FastOutSlowInEasing),
            label = "live",
        ) { visible ->
            if (visible != null) {
                images.image(source, visible, Modifier.fillMaxSize(), {}, {})
            }
        }
        if (path != shown) {
            key(path) {
                images.image(source, path, Modifier.fillMaxSize().alpha(0f), {}, { shown = path })
            }
        }
    }
}

@Composable
private fun SlideFrame(
    metrics: LiveMetrics,
    modifier: Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(metrics.slideRadius)
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(AtrilTheme.colors.surface)
                .border(1.dp, AtrilTheme.colors.outline, shape),
        content = content,
    )
}

@Composable
private fun SlideImage(
    source: SlideSource,
    path: String?,
    modifier: Modifier,
    imageModifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
) {
    if (path == null) {
        Box(modifier) { placeholder() }
        return
    }
    var attempt by remember(path) { mutableIntStateOf(0) }
    var failed by remember(path) { mutableStateOf(false) }
    Box(modifier) {
        if (failed) placeholder()
        key(attempt) {
            LocalSlideImages.current.image(
                source,
                path,
                Modifier.fillMaxSize().then(imageModifier),
                { failed = true },
                { failed = false },
            )
        }
    }
    LaunchedEffect(failed, attempt) {
        if (failed) {
            delay(IMAGE_RETRY_MILLIS)
            attempt++
        }
    }
}

@Composable
private fun CounterRow(
    slide: SlideContent,
    connection: Connection,
    metrics: LiveMetrics,
    full: Boolean,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        CounterLine(slide, connection, metrics, full, Modifier.weight(1f))
        if (slide.clicksRemaining > 0 && slide.ended == null) {
            Spacer(Modifier.width(12.dp))
            ClicksText(slide, metrics)
        }
    }
}

@Composable
private fun CounterBlock(
    slide: SlideContent,
    connection: Connection,
    metrics: LiveMetrics,
    full: Boolean,
    modifier: Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        CounterLine(slide, connection, metrics, full, Modifier.fillMaxWidth())
        ClicksText(slide, metrics)
    }
}

@Composable
private fun ClicksText(
    slide: SlideContent,
    metrics: LiveMetrics,
) {
    val pending = slide.clicksRemaining > 0 && slide.ended == null
    Text(
        text =
            if (pending) {
                pluralStringResource(R.plurals.live_clicks, slide.clicksRemaining, slide.clicksRemaining)
            } else {
                ""
            },
        style = metrics.chip,
        color = AtrilTheme.colors.brand,
    )
}

@Composable
private fun counterText(
    slide: SlideContent,
    full: Boolean,
): String {
    val position = slide.position ?: return stringResource(R.string.live_hidden)
    return if (full) {
        stringResource(R.string.live_counter, position, slide.total)
    } else {
        stringResource(R.string.live_counter_short, position, slide.total)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterLine(
    slide: SlideContent,
    connection: Connection,
    metrics: LiveMetrics,
    full: Boolean,
    modifier: Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (slide.position != null) {
            val counter = counterText(slide, full = true)
            Text(
                text = counterText(slide, full),
                style = metrics.counter,
                color = AtrilTheme.colors.textPrimary,
                modifier =
                    Modifier.semantics {
                        contentDescription = counter
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        } else {
            StatusChip(stringResource(R.string.live_hidden), Tone.Neutral, Modifier, metrics.chip)
        }
        if (slide.paused) {
            StatusChip(stringResource(R.string.live_paused), Tone.Warning, Modifier, metrics.chip)
        }
        if (slide.powerPointBusy) {
            StatusChip(stringResource(R.string.live_busy), Tone.Warning, Modifier, metrics.chip)
        }
        if (connection == Connection.Unstable) {
            StatusChip(stringResource(R.string.live_unstable), Tone.Warning, Modifier, metrics.chip)
        }
    }
}

@Composable
private fun SectionLabel(
    text: Int,
    metrics: LiveMetrics,
) {
    Text(
        stringResource(text),
        style = cappedStyle(metrics.label),
        color = AtrilTheme.colors.textSecondary,
        maxLines = 1,
    )
}

@Composable
private fun NextSlide(
    next: NextContent,
    aspectRatio: Float,
    source: SlideSource,
    metrics: LiveMetrics,
    modifier: Modifier,
) {
    when (next) {
        NextContent.Last -> {
            SlideFrame(metrics, modifier.aspectRatio(aspectRatio)) {
                Text(
                    stringResource(R.string.live_last),
                    style = if (metrics == LiveMetrics.Tablet) metrics.notice else metrics.chip,
                    color = AtrilTheme.colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(12.dp),
                )
            }
        }

        is NextContent.Slide -> {
            SlideFrame(metrics, modifier.aspectRatio(aspectRatio)) {
                SlideImage(source, next.image, Modifier.fillMaxSize()) {
                    Box(
                        Modifier.fillMaxSize().background(AtrilTheme.colors.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.live_next_number, next.index),
                            style = metrics.chip,
                            color = AtrilTheme.colors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Notes(
    slide: SlideContent,
    size: TextUnit,
    modifier: Modifier,
    background: androidx.compose.ui.graphics.Color,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(slide.index) { scroll.scrollTo(0) }
    val empty = slide.notes.isBlank()
    val room = with(LocalDensity.current) { MORE_ROOM.roundToPx() }
    var padded by remember { mutableStateOf(false) }
    val overflows = scroll.maxValue != Int.MAX_VALUE && scroll.maxValue - (if (padded) room else 0) > 0
    LaunchedEffect(overflows) { padded = overflows }
    Box(modifier.fillMaxWidth()) {
        Text(
            text = if (empty) stringResource(R.string.live_no_notes) else slide.notes,
            style =
                TextStyle(
                    fontFamily = AtkinsonHyperlegibleNext,
                    fontSize = size,
                    lineHeight = LiveMetrics.NOTES_LINE_HEIGHT.em,
                ),
            color = if (empty) AtrilTheme.colors.textSecondary else AtrilTheme.colors.textPrimary,
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(bottom = if (padded) MORE_ROOM else 0.dp),
        )
        if (overflows && scroll.canScrollForward) {
            Text(
                text = stringResource(R.string.live_more_notes),
                style = MaterialTheme.typography.labelMedium,
                color = AtrilTheme.colors.textPrimary,
                modifier =
                    Modifier
                        .align(
                            Alignment.BottomStart,
                        ).fillMaxWidth()
                        .background(background)
                        .padding(top = 8.dp),
            )
        }
    }
}

private const val TABLET_MIN_DP = 600f
private const val MEDIUM_MIN_DP = 600f
private const val SHORT_MAX_DP = 480f
private const val PAIR_FRACTION = 0.55f
private const val SHORT_PAIR_FRACTION = 0.45f
private const val LARGE_PAIR_FRACTION = 0.7f
private const val SHORT_LARGE_PAIR_FRACTION = 0.6f
private val PANE_GAP = 12.dp
private val PANE_LABEL_GAP = 6.dp
private val PHONE_NOTES_MIN = 160.dp
private val PHONE_NOTES_GAP = 16.dp
private val MORE_ROOM = 40.dp
private val PHONE_NEXT_MIN = 96.dp
private val PHONE_NEXT_MAX = 160.dp
private const val TICK_MILLIS = 1_000L
private const val SLIDE_FADE_MILLIS = 160
private const val ZOOM_ANIMATION_MILLIS = 150
private const val IMAGE_RETRY_MILLIS = 3_000L
private const val DISCONNECTED_DIM = 0.4f
private const val CENTER = 0.5f
private const val SAMPLE = "0"
