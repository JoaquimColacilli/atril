package com.joaquimcolacilli.atril.feature.live

import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import kotlinx.coroutines.delay
import com.joaquimcolacilli.atril.core.designsystem.R as DesignR

@Composable
internal fun LiveControls(
    metrics: LiveMetrics,
    settings: LiveSettings,
    actions: LiveActions,
    initiallyVisible: Boolean,
    content: @Composable () -> Unit,
) {
    var visible by rememberSaveable { androidx.compose.runtime.mutableStateOf(initiallyVisible) }
    var uses by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val accessibility = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    val timeout =
        remember(accessibility) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && accessibility != null) {
                val flags =
                    AccessibilityManager.FLAG_CONTENT_CONTROLS or AccessibilityManager.FLAG_CONTENT_ICONS or
                        AccessibilityManager.FLAG_CONTENT_TEXT
                accessibility.getRecommendedTimeoutMillis(HIDE_AFTER_MILLIS.toInt(), flags).toLong()
            } else {
                HIDE_AFTER_MILLIS
            }
        }
    LaunchedEffect(visible, uses) {
        if (visible && accessibility?.isTouchExplorationEnabled != true) {
            delay(timeout)
            visible = false
        }
    }
    val base = LocalViewConfiguration.current
    val configuration = remember(base) { SlowLongPress(base) }
    val label = stringResource(R.string.live_show_controls)
    val show = {
        visible = true
        uses++
    }
    CompositionLocalProvider(LocalViewConfiguration provides configuration) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onLongPress = { show() }) }
                .semantics {
                    onLongClick(label) {
                        show()
                        true
                    }
                },
        ) {
            content()
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(STATE_FADE_MILLIS)),
                exit = fadeOut(tween(STATE_FADE_MILLIS)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                ControlsBar(metrics, settings, actions) { uses++ }
            }
        }
    }
}

private class SlowLongPress(
    private val base: ViewConfiguration,
) : ViewConfiguration by base {
    override val longPressTimeoutMillis: Long
        get() = maxOf(LONG_PRESS_MILLIS, base.longPressTimeoutMillis)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsBar(
    metrics: LiveMetrics,
    settings: LiveSettings,
    actions: LiveActions,
    onUse: () -> Unit,
) {
    val colors = AtrilTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.surfaceRaised)
                .windowInsetsPadding(
                    WindowInsets.systemBarsIgnoringVisibility
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ).padding(horizontal = if (metrics == LiveMetrics.Tablet) metrics.margin else 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ControlButton(
            Modifier.weight(1f),
            metrics,
            stringResource(R.string.control_smaller),
            selected = null,
            onClick = {
                actions.onNotesSize(metrics, -1)
                onUse()
            },
        ) { tint ->
            Text(
                stringResource(R.string.control_letter),
                fontSize = 16.sp,
                color = tint,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        ControlButton(
            Modifier.weight(1f),
            metrics,
            stringResource(R.string.control_larger),
            selected = null,
            onClick = {
                actions.onNotesSize(metrics, 1)
                onUse()
            },
        ) { tint ->
            Text(
                stringResource(R.string.control_letter),
                fontSize = 26.sp,
                color = tint,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        ControlButton(
            Modifier.weight(1f),
            metrics,
            stringResource(R.string.control_next),
            selected = settings.showNext,
            onClick = {
                actions.onToggleNext()
                onUse()
            },
        ) { tint -> Icon(painterResource(DesignR.drawable.ic_next_panel), null, tint = tint) }
        ControlButton(
            Modifier.weight(1f),
            metrics,
            stringResource(R.string.control_notes),
            selected = settings.showNotes,
            onClick = {
                actions.onToggleNotes()
                onUse()
            },
        ) { tint -> Icon(painterResource(DesignR.drawable.ic_notes), null, tint = tint) }
        ControlButton(
            Modifier.weight(1f),
            metrics,
            stringResource(R.string.control_settings),
            selected = null,
            onClick = {
                onUse()
                actions.onOpenSettings()
            },
        ) { tint -> Icon(painterResource(DesignR.drawable.ic_settings), null, tint = tint) }
    }
}

@Composable
private fun ControlButton(
    modifier: Modifier,
    metrics: LiveMetrics,
    label: String,
    selected: Boolean?,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val colors = AtrilTheme.colors
    val interaction =
        if (selected == null) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier.toggleable(value = selected, role = Role.Switch, onValueChange = { onClick() })
        }
    val tint = if (selected == false) colors.textSecondary else colors.textPrimary
    Column(
        modifier =
            modifier
                .heightIn(min = 64.dp)
                .clip(RoundedCornerShape(12.dp))
                .then(interaction)
                .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { icon(tint) }
        Spacer(Modifier.height(4.dp))
        val labelStyle =
            if (metrics ==
                LiveMetrics.Tablet
            ) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.labelSmall
            }
        BasicText(
            label,
            style = labelStyle.copy(color = tint),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = MIN_LABEL_SP.sp, maxFontSize = labelStyle.fontSize),
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .width(20.dp)
                .height(3.dp)
                .background(if (selected == true) colors.brand else Color.Transparent, RoundedCornerShape(2.dp)),
        )
    }
}

private const val HIDE_AFTER_MILLIS = 4_000L
private const val MIN_LABEL_SP = 10
private const val LONG_PRESS_MILLIS = 600L
private const val STATE_FADE_MILLIS = 200
