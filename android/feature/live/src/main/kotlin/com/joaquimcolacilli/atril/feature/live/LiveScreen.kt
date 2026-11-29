package com.joaquimcolacilli.atril.feature.live

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    val onNotesSize: (LiveMetrics, Int) -> Unit,
    val onToggleNext: () -> Unit,
    val onToggleNotes: () -> Unit,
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
        val side = if (maxWidth.value >= EXPANDED_MIN_DP) 0.35f else 0.40f
        when (state) {
            LiveUiState.Loading -> {}

            is LiveUiState.Connecting -> {
                MessageScreen(
                    title = stringResource(R.string.live_connecting, state.hostName),
                    top = { AtrilGlyph(size = 48.dp) },
                )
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
                LiveControls(metrics, settings, actions, controlsVisible) {
                    Slides(state, settings, metrics, wide, side, short, actions)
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
    sideFraction: Float,
    short: Boolean,
    actions: LiveActions,
) {
    val slide = state.slide
    val notes = notesSize(metrics, settings.notesSizeSp)
    val connection = state.bar.connection
    val upcoming = slide.next
    if (upcoming is NextContent.Slide &&
        upcoming.image != null
    ) {
        LocalSlideImages.current.prefetch(state.source, upcoming.image)
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(liveInsets())) {
        TopBarRow(state.bar, metrics, actions.onReconnect)
        if (wide) {
            val hasSide = settings.showNext || settings.showNotes
            val side = if (notes.large) 0.5f else sideFraction
            Row(
                Modifier
                    .weight(
                        1f,
                    ).fillMaxWidth()
                    .padding(start = metrics.margin, end = metrics.margin, bottom = metrics.margin),
            ) {
                Column(Modifier.weight(if (hasSide) 1f - side else 1f).fillMaxHeight()) {
                    CurrentSlide(
                        slide,
                        state.source,
                        connection,
                        metrics,
                        Modifier.weight(1f, fill = false).fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    CounterRow(slide, connection, metrics, full = true)
                }
                if (hasSide) {
                    Spacer(Modifier.width(metrics.margin))
                    SidePanel(
                        slide,
                        state.source,
                        settings,
                        metrics,
                        notes,
                        notes.large || short,
                        Modifier.weight(side).fillMaxHeight(),
                    )
                }
            }
        } else {
            Column(
                Modifier
                    .weight(
                        1f,
                    ).fillMaxWidth()
                    .padding(start = metrics.margin, end = metrics.margin, bottom = metrics.margin),
            ) {
                CurrentSlide(slide, state.source, connection, metrics, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                CounterRow(slide, connection, metrics, full = false)
                if (settings.showNext) {
                    Spacer(Modifier.height(12.dp))
                    NextRow(slide, state.source, metrics)
                }
                if (settings.showNotes) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(R.string.live_label_notes, metrics)
                    Spacer(Modifier.height(8.dp))
                    Notes(slide, notes.size, Modifier.weight(1f), AtrilTheme.colors.background)
                }
            }
        }
    }
}

private data class NotesSize(
    val size: TextUnit,
    val large: Boolean,
)

@Composable
private fun notesSize(
    metrics: LiveMetrics,
    ownSp: Int?,
): NotesSize {
    val fontScale = LocalDensity.current.fontScale
    val own = metrics.clampNotes(ownSp)
    val effective = min(own * fontScale, LiveMetrics.NOTES_EFFECTIVE_MAX_SP.toFloat())
    return NotesSize((effective / fontScale).sp, effective > LARGE_NOTES_SP)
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
private fun CurrentSlide(
    slide: SlideContent,
    source: SlideSource,
    connection: Connection,
    metrics: LiveMetrics,
    modifier: Modifier,
) {
    val notice =
        when {
            slide.ended == EndReason.ShowEnded -> R.string.live_ended
            slide.ended == EndReason.PowerPointClosed -> R.string.live_powerpoint_closed
            slide.projection == Projection.Black -> R.string.live_black
            slide.projection == Projection.White -> R.string.live_white
            else -> null
        }
    val disconnected =
        (connection is Connection.Reconnecting && connection.notice != null) || connection == Connection.Unpaired
    val alpha =
        when {
            slide.ended == null && slide.projection != Projection.Normal -> PROJECTION_DIM
            slide.ended != null || disconnected -> DISCONNECTED_DIM
            else -> 1f
        }
    Box(modifier, contentAlignment = Alignment.TopStart) {
        SlideFrame(metrics, Modifier.aspectRatio(slide.aspectRatio)) {
            Crossfade(
                targetState = slide.index to slide.image,
                animationSpec = tween(SLIDE_FADE_MILLIS, easing = FastOutSlowInEasing),
                label = "slide",
            ) { (index, image) ->
                SlideImage(source, image, Modifier.fillMaxSize().alpha(alpha)) {
                    Column(
                        modifier = Modifier.fillMaxSize().background(AtrilTheme.colors.surface),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("$index", style = metrics.slideNumber, color = AtrilTheme.colors.textPrimary)
                        Text(
                            stringResource(R.string.live_image_pending),
                            style = metrics.chip,
                            color = AtrilTheme.colors.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            if (notice != null) {
                Text(
                    text = stringResource(notice),
                    style = metrics.notice,
                    color = AtrilTheme.colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                            .background(AtrilTheme.colors.surfaceRaised, RoundedCornerShape(12.dp))
                            .border(1.dp, AtrilTheme.colors.outline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                )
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
            LocalSlideImages.current.image(source, path, Modifier.fillMaxSize(), { failed = true }, { failed = false })
        }
    }
    LaunchedEffect(failed, attempt) {
        if (failed) {
            delay(IMAGE_RETRY_MILLIS)
            attempt++
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterRow(
    slide: SlideContent,
    connection: Connection,
    metrics: LiveMetrics,
    full: Boolean,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val position = slide.position
            if (position != null) {
                val counter = stringResource(R.string.live_counter, position, slide.total)
                val visible = if (full) counter else stringResource(R.string.live_counter_short, position, slide.total)
                Text(
                    text = visible,
                    style = metrics.counter,
                    color = AtrilTheme.colors.textPrimary,
                    modifier =
                        Modifier.align(Alignment.CenterVertically).semantics {
                            contentDescription = counter
                            liveRegion = LiveRegionMode.Polite
                        },
                )
            } else {
                StatusChip(
                    stringResource(R.string.live_hidden),
                    Tone.Neutral,
                    Modifier.align(Alignment.CenterVertically),
                    metrics.chip,
                )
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
            if (connection == Connection.Unstable) {
                StatusChip(
                    stringResource(R.string.live_unstable),
                    Tone.Warning,
                    Modifier.align(Alignment.CenterVertically),
                    metrics.chip,
                )
            }
        }
        if (slide.clicksRemaining > 0 && slide.ended == null) {
            Spacer(Modifier.width(12.dp))
            Text(
                pluralStringResource(R.plurals.live_clicks, slide.clicksRemaining, slide.clicksRemaining),
                style = metrics.chip,
                color = AtrilTheme.colors.brand,
            )
        }
    }
}

@Composable
private fun SectionLabel(
    text: Int,
    metrics: LiveMetrics,
) {
    Text(stringResource(text), style = metrics.label, color = AtrilTheme.colors.textSecondary)
}

@Composable
private fun SidePanel(
    slide: SlideContent,
    source: SlideSource,
    settings: LiveSettings,
    metrics: LiveMetrics,
    notes: NotesSize,
    compactNext: Boolean,
    modifier: Modifier,
) {
    val panel = AtrilTheme.colors.surface
    Column(modifier.background(panel, RoundedCornerShape(metrics.slideRadius)).padding(20.dp)) {
        if (settings.showNext) {
            val next = slide.next
            if (compactNext) {
                Text(
                    text =
                        if (next is NextContent.Slide) {
                            stringResource(
                                R.string.live_next_number,
                                next.index,
                            )
                        } else {
                            stringResource(R.string.live_last)
                        },
                    style = metrics.chip,
                    color = AtrilTheme.colors.textPrimary,
                )
            } else {
                SectionLabel(R.string.live_label_next, metrics)
                Spacer(Modifier.height(8.dp))
                NextSlide(next, slide.aspectRatio, source, metrics, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(24.dp))
        }
        if (settings.showNotes) {
            SectionLabel(R.string.live_label_notes, metrics)
            Spacer(Modifier.height(8.dp))
            Notes(slide, notes.size, Modifier.weight(1f), panel)
        }
    }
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
private fun NextRow(
    slide: SlideContent,
    source: SlideSource,
    metrics: LiveMetrics,
) {
    val next = slide.next
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        NextSlide(next, slide.aspectRatio, source, metrics, Modifier.fillMaxWidth(NEXT_THUMB_FRACTION))
        if (next is NextContent.Slide) {
            Spacer(Modifier.width(12.dp))
            Column {
                SectionLabel(R.string.live_label_next, metrics)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.live_slide_number, next.index),
                    style = metrics.chip,
                    color = AtrilTheme.colors.textPrimary,
                )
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
                    .verticalScroll(
                        scroll,
                    ).padding(bottom = if (scroll.canScrollForward) 40.dp else 0.dp),
        )
        if (scroll.canScrollForward) {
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
private const val EXPANDED_MIN_DP = 840f
private const val SHORT_MAX_DP = 480f
private const val LARGE_NOTES_SP = 32f
private const val TICK_MILLIS = 1_000L
private const val SLIDE_FADE_MILLIS = 160
private const val IMAGE_RETRY_MILLIS = 3_000L
private const val PROJECTION_DIM = 0.2f
private const val DISCONNECTED_DIM = 0.4f
private const val NEXT_THUMB_FRACTION = 0.4f
