package com.joaquimcolacilli.atril.feature.live

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joaquimcolacilli.atril.core.data.HostStore
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.data.PairingRepository
import com.joaquimcolacilli.atril.core.data.SessionRepository
import com.joaquimcolacilli.atril.core.data.SettingsStore
import com.joaquimcolacilli.atril.core.data.di.ApplicationScope
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveViewModel
    @Inject
    constructor(
        private val sessions: SessionRepository,
        private val settingsStore: SettingsStore,
        private val hosts: HostStore,
        private val pairing: PairingRepository,
        @param:ApplicationScope private val applicationScope: CoroutineScope,
    ) : ViewModel() {
        private val reducer = LiveReducer()

        private val ticks =
            flow {
                while (true) {
                    emit(SystemClock.elapsedRealtime())
                    delay(TICK_MILLIS)
                }
            }

        val state: StateFlow<LiveUiState> =
            combine(sessions.state, ticks) { session, now -> reducer.reduce(session, now) }
                .distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LiveUiState.Loading)

        val settings: StateFlow<LiveSettings> =
            settingsStore.settings.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                LiveSettings(notesSizeSp = null, showNext = true, showNotes = true),
            )

        private val viewState = MutableStateFlow(ViewState.Default)
        private var viewChosen = false
        val view: StateFlow<ViewState> = viewState.asStateFlow()

        init {
            viewModelScope.launch {
                val saved = settingsStore.settings.first()
                if (!viewChosen) {
                    viewState.value =
                        ViewState.from(PanelLayout.read(saved.viewPanel, saved.viewSize) ?: PanelLayout.Default)
                }
            }
        }

        fun chooseView(
            panel: ViewPanel,
            mode: ViewMode,
        ) {
            applyView(viewState.value.choose(panel, mode))
        }

        fun exitExpanded() {
            applyView(viewState.value.exitExpanded())
        }

        private fun applyView(next: ViewState) {
            viewChosen = true
            viewState.value = next
            val layout = next.settled
            applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                settingsStore.setView(layout.panel.stored, layout.size.stored)
            }
        }

        fun changeNotesSize(
            metrics: LiveMetrics,
            steps: Int,
        ) {
            val current = metrics.clampNotes(settings.value.notesSizeSp)
            val next = metrics.clampNotes(current + steps * LiveMetrics.NOTES_STEP_SP)
            viewModelScope.launch { settingsStore.setNotesSize(next) }
        }

        fun toggleNext() {
            val show = !settings.value.showNext
            viewModelScope.launch { settingsStore.setShowNext(show) }
        }

        fun toggleNotes() {
            val show = !settings.value.showNotes
            viewModelScope.launch { settingsStore.setShowNotes(show) }
        }

        fun reconnect() {
            viewModelScope.launch { sessions.forget() }
        }

        fun unpair() {
            applicationScope.launch {
                val host = hosts.host.first() ?: return@launch
                sessions.forget()
                pairing.unpair(host)
            }
        }

        private companion object {
            const val TICK_MILLIS = 1_000L
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
