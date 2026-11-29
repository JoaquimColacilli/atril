package com.joaquimcolacilli.atril.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.designsystem.AtkinsonHyperlegibleNext
import com.joaquimcolacilli.atril.core.designsystem.AtrilSecondaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import kotlinx.coroutines.delay
import kotlin.math.min

@Composable
fun SettingsRoute(
    version: String,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val host by viewModel.host.collectAsStateWithLifecycle()
    val showRunning by viewModel.showRunning.collectAsStateWithLifecycle()
    val back by rememberUpdatedState(onBack)
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(showRunning, touches) {
        if (showRunning) {
            delay(IDLE_RETURN_MILLIS)
            back()
        }
    }
    Box(
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touches++
            }
        },
    ) {
        SettingsScreen(
            settings = settings,
            hostName = host?.name,
            version = version,
            onNotesSize = viewModel::changeNotesSize,
            onShowNext = viewModel::setShowNext,
            onShowNotes = viewModel::setShowNotes,
            onUnpair = viewModel::unpair,
            onBack = onBack,
        )
    }
}

@Composable
fun SettingsScreen(
    settings: LiveSettings,
    hostName: String?,
    version: String,
    onNotesSize: (LiveMetrics, Int) -> Unit,
    onShowNext: (Boolean) -> Unit,
    onShowNotes: (Boolean) -> Unit,
    onUnpair: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = AtrilTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        val metrics =
            if (min(maxWidth.value, maxHeight.value) >=
                TABLET_MIN_DP
            ) {
                LiveMetrics.Tablet
            } else {
                LiveMetrics.Phone
            }
        val notes = metrics.clampNotes(settings.notesSizeSp)
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(24.dp)) {
                Text(
                    stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.settings_notes_size),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AtrilSecondaryButton(
                        stringResource(R.string.control_smaller),
                        { onNotesSize(metrics, -1) },
                        enabled =
                            notes > metrics.notesMinSp,
                    )
                    Text(
                        "$notes",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textPrimary,
                    )
                    AtrilSecondaryButton(
                        stringResource(R.string.control_larger),
                        { onNotesSize(metrics, 1) },
                        enabled =
                            notes < metrics.notesMaxSp,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.settings_notes_preview),
                    style =
                        TextStyle(
                            fontFamily = AtkinsonHyperlegibleNext,
                            fontSize = notes.sp,
                            lineHeight = LiveMetrics.NOTES_LINE_HEIGHT.em,
                        ),
                    color = colors.textPrimary,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(colors.surface, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                )
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = colors.outline)
                ToggleRow(stringResource(R.string.settings_show_next), settings.showNext, onShowNext)
                HorizontalDivider(color = colors.outline)
                ToggleRow(stringResource(R.string.settings_show_notes), settings.showNotes, onShowNotes)
                HorizontalDivider(color = colors.outline)
                if (hostName != null) {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        stringResource(R.string.settings_paired_with, hostName),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(12.dp))
                    AtrilSecondaryButton(stringResource(R.string.action_unpair), onUnpair, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(32.dp))
                AtrilSecondaryButton(stringResource(R.string.action_back), onBack, Modifier.fillMaxWidth())
                Spacer(Modifier.height(32.dp))
                Text(
                    stringResource(R.string.settings_version, version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.settings_font),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = AtrilTheme.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = AtrilTheme.colors.background,
                    checkedTrackColor = AtrilTheme.colors.brand,
                    uncheckedThumbColor = AtrilTheme.colors.textSecondary,
                    uncheckedTrackColor = AtrilTheme.colors.surfaceRaised,
                    uncheckedBorderColor = AtrilTheme.colors.textSecondary,
                ),
        )
    }
}

private const val TABLET_MIN_DP = 600f
private const val IDLE_RETURN_MILLIS = 30_000L
