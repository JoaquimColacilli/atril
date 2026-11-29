package com.joaquimcolacilli.atril.feature.connect

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joaquimcolacilli.atril.core.data.PairingRepository
import com.joaquimcolacilli.atril.core.data.PairingResult
import com.joaquimcolacilli.atril.core.model.HostAddress
import com.joaquimcolacilli.atril.core.model.PairingLink
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
sealed interface PairingUiState {
    data object Idle : PairingUiState

    data class Pairing(
        val hostName: String?,
    ) : PairingUiState

    data class Failed(
        val error: PairingError,
        val retryAfterSeconds: Int? = null,
    ) : PairingUiState

    data class Paired(
        val hostName: String,
    ) : PairingUiState
}

enum class PairingError {
    InvalidAddress,
    InvalidCode,
    TooManyAttempts,
    Unreachable,
    ForbiddenNetwork,
    Incompatible,
    Failed,
    ForeignQr,
}

@HiltViewModel
class ConnectViewModel
    @Inject
    constructor(
        private val pairing: PairingRepository,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<PairingUiState>(PairingUiState.Idle)
        val state: StateFlow<PairingUiState> = mutableState.asStateFlow()

        fun scanned(raw: String?) {
            val link = raw?.let(PairingLink::parse)
            if (link == null) {
                mutableState.value = PairingUiState.Failed(PairingError.ForeignQr)
            } else {
                pair(link)
            }
        }

        fun pair(link: PairingLink) {
            start(link.name) { pairing.pair(link) }
        }

        fun pair(
            address: String,
            code: String,
            pickerApproved: Boolean = false,
        ) {
            val parsed = HostAddress.parse(address)
            if (parsed == null) {
                mutableState.value = PairingUiState.Failed(PairingError.InvalidAddress)
                return
            }
            start(null) { pairing.pair(parsed, code, pickerApproved) }
        }

        fun dismiss() {
            if (mutableState.value !is PairingUiState.Pairing) mutableState.value = PairingUiState.Idle
        }

        private fun start(
            hostName: String?,
            block: suspend () -> PairingResult,
        ) {
            if (mutableState.value is PairingUiState.Pairing) return
            mutableState.value = PairingUiState.Pairing(hostName)
            viewModelScope.launch { mutableState.value = block().toUiState() }
        }
    }

private fun PairingResult.toUiState(): PairingUiState =
    when (this) {
        is PairingResult.Paired -> PairingUiState.Paired(host.name)
        PairingResult.InvalidCode -> PairingUiState.Failed(PairingError.InvalidCode)
        is PairingResult.TooManyAttempts -> PairingUiState.Failed(PairingError.TooManyAttempts, retryAfterSeconds)
        PairingResult.Unreachable -> PairingUiState.Failed(PairingError.Unreachable)
        PairingResult.ForbiddenNetwork -> PairingUiState.Failed(PairingError.ForbiddenNetwork)
        PairingResult.Incompatible -> PairingUiState.Failed(PairingError.Incompatible)
        PairingResult.Failed -> PairingUiState.Failed(PairingError.Failed)
    }
