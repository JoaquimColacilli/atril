package com.joaquimcolacilli.atril.feature.live

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import kotlinx.coroutines.delay

@Composable
fun LiveRoute(
    onScanQr: () -> Unit,
    onEnterAddress: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LiveViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    KeepScreenOn()
    Immersive()
    var exitArmed by remember { mutableStateOf(false) }
    BackHandler(enabled = !exitArmed) { exitArmed = true }
    LaunchedEffect(exitArmed) {
        if (exitArmed) {
            delay(EXIT_WINDOW_MILLIS)
            exitArmed = false
        }
    }
    val actions =
        remember(viewModel, onScanQr, onEnterAddress, onOpenSettings) {
            LiveActions(
                onReconnect = viewModel::reconnect,
                onScanQr = onScanQr,
                onEnterAddress = onEnterAddress,
                onOpenSettings = onOpenSettings,
                onNotesSize = viewModel::changeNotesSize,
                onToggleNext = viewModel::toggleNext,
                onToggleNotes = viewModel::toggleNotes,
                onUnpair = viewModel::unpair,
                onChooseView = viewModel::chooseView,
                onExitExpanded = viewModel::exitExpanded,
            )
        }
    Box(Modifier.fillMaxSize()) {
        LiveScreen(state, settings, actions, view = view)
        if (exitArmed) {
            Text(
                text = stringResource(R.string.live_back_again),
                style = MaterialTheme.typography.labelLarge,
                color = AtrilTheme.colors.textPrimary,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(bottom = 32.dp)
                        .background(AtrilTheme.colors.surfaceRaised, RoundedCornerShape(12.dp))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Immersive() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

private const val EXIT_WINDOW_MILLIS = 2_500L
