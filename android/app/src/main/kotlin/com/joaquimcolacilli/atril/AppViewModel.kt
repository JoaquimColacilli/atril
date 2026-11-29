package com.joaquimcolacilli.atril

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joaquimcolacilli.atril.core.data.HostStore
import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.SessionRepository
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.discovery.HostDiscovery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface AppMode {
    data object Starting : AppMode

    data class Connect(
        val unpairedFrom: String?,
    ) : AppMode

    data object Live : AppMode
}

fun appModeOf(state: SessionState): AppMode =
    when (state) {
        SessionState.Starting -> AppMode.Starting
        SessionState.Unpaired -> AppMode.Connect(unpairedFrom = null)
        is SessionState.Unauthorized -> if (state.last?.show == null) AppMode.Connect(state.host.name) else AppMode.Live
        else -> AppMode.Live
    }

@HiltViewModel
class AppViewModel
    @Inject
    constructor(
        sessions: SessionRepository,
        hosts: HostStore,
        val discovery: HostDiscovery,
    ) : ViewModel() {
        val mode: StateFlow<AppMode> =
            sessions.state
                .map(::appModeOf)
                .distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AppMode.Starting)

        val host: StateFlow<PairedHost?> =
            hosts.host.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                null,
            )

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
