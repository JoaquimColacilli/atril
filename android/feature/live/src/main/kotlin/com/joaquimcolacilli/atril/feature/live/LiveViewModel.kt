package com.joaquimcolacilli.atril.feature.live

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.data.SessionRepository
import com.joaquimcolacilli.atril.core.data.SettingsStore
import com.joaquimcolacilli.atril.core.designsystem.LiveMetrics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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

        private companion object {
            const val TICK_MILLIS = 1_000L
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
