package com.joaquimcolacilli.atril.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joaquimcolacilli.atril.core.data.HostStore
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.PairingRepository
import com.joaquimcolacilli.atril.core.data.SessionRepository
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.data.SettingsStore
import com.joaquimcolacilli.atril.core.data.di.ApplicationScope
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import com.joaquimcolacilli.atril.core.model.ShowStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val settingsStore: SettingsStore,
        private val hosts: HostStore,
        private val pairing: PairingRepository,
        private val sessions: SessionRepository,
        @param:ApplicationScope private val applicationScope: CoroutineScope,
    ) : ViewModel() {
        val settings: StateFlow<LiveSettings> =
            settingsStore.settings.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                LiveSettings(notesSizeSp = null, showNext = true, showNotes = true),
            )

        val host: StateFlow<PairedHost?> =
            hosts.host.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                null,
            )

        val showRunning: StateFlow<Boolean> =
            sessions.state
                .map { state ->
                    val show = (state as? SessionState.Live)?.snapshot?.show
                    show != null && show.status != ShowStatus.ENDED
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

        fun changeNotesSize(
            metrics: LiveMetrics,
            steps: Int,
        ) {
            val current = metrics.clampNotes(settings.value.notesSizeSp)
            val next = metrics.clampNotes(current + steps * LiveMetrics.NOTES_STEP_SP)
            viewModelScope.launch { settingsStore.setNotesSize(next) }
        }

        fun setShowNext(show: Boolean) {
            viewModelScope.launch { settingsStore.setShowNext(show) }
        }

        fun setShowNotes(show: Boolean) {
            viewModelScope.launch { settingsStore.setShowNotes(show) }
        }

        fun unpair() {
            applicationScope.launch {
                val host = hosts.host.first() ?: return@launch
                sessions.forget()
                pairing.unpair(host)
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
