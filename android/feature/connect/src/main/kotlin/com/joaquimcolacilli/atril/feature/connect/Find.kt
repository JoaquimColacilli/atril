package com.joaquimcolacilli.atril.feature.connect

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joaquimcolacilli.atril.core.designsystem.AtrilGlyph
import com.joaquimcolacilli.atril.core.designsystem.AtrilPrimaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilSecondaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.InlineNotice
import com.joaquimcolacilli.atril.core.designsystem.MessageScreen
import com.joaquimcolacilli.atril.core.designsystem.Tone
import com.joaquimcolacilli.atril.core.discovery.FoundHost
import com.joaquimcolacilli.atril.core.discovery.HostDiscovery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
data class FindUiState(
    val hosts: List<FoundHost>,
    val gaveUp: Boolean,
)

@HiltViewModel
class FindViewModel
    @Inject
    constructor(
        discovery: HostDiscovery,
    ) : ViewModel() {
        private val patience =
            flow {
                emit(false)
                delay(GIVE_UP_MILLIS)
                emit(true)
            }

        val state: StateFlow<FindUiState> =
            combine(discovery.hosts().catch { emit(emptyList()) }, patience) { hosts, waited ->
                FindUiState(hosts, gaveUp = waited && hosts.isEmpty())
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                FindUiState(emptyList(), gaveUp = false),
            )

        private companion object {
            const val GIVE_UP_MILLIS = 8_000L
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }

@Composable
fun FindScreen(
    state: FindUiState,
    onPick: (FoundHost) -> Unit,
    onScan: () -> Unit,
    onEnterAddress: () -> Unit,
    onBack: () -> Unit,
) {
    MessageScreen(
        title = stringResource(R.string.find_title),
        body = if (state.hosts.isEmpty() && !state.gaveUp) stringResource(R.string.find_searching) else null,
        top = { AtrilGlyph(size = 48.dp) },
    ) {
        state.hosts.forEach { host ->
            AtrilPrimaryButton(host.name, { onPick(host) }, Modifier.fillMaxWidth())
        }
        if (state.gaveUp) {
            InlineNotice(stringResource(R.string.find_none), Tone.Warning)
            AtrilPrimaryButton(stringResource(R.string.action_scan_qr), onScan, Modifier.fillMaxWidth())
            AtrilSecondaryButton(stringResource(R.string.action_enter_address), onEnterAddress, Modifier.fillMaxWidth())
        }
        AtrilSecondaryButton(stringResource(R.string.action_back), onBack, Modifier.fillMaxWidth())
        if (state.hosts.isNotEmpty()) {
            Text(
                stringResource(R.string.find_searching),
                style = MaterialTheme.typography.bodyMedium,
                color = AtrilTheme.colors.textSecondary,
            )
        }
    }
}
