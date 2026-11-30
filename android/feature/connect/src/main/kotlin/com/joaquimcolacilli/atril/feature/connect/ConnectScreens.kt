package com.joaquimcolacilli.atril.feature.connect

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.joaquimcolacilli.atril.core.designsystem.AtrilGlyph
import com.joaquimcolacilli.atril.core.designsystem.AtrilPrimaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilSecondaryButton
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.designsystem.InlineNotice
import com.joaquimcolacilli.atril.core.designsystem.MessageScreen
import com.joaquimcolacilli.atril.core.designsystem.StatusChip
import com.joaquimcolacilli.atril.core.designsystem.StatusDot
import com.joaquimcolacilli.atril.core.designsystem.Tone
import com.joaquimcolacilli.atril.core.discovery.FoundHost
import kotlinx.coroutines.delay

enum class WelcomeMessage { ForeignQr, ScannerUnavailable, ScannerFailed }

@Composable
fun WelcomeScreen(
    unpairedFrom: String?,
    message: WelcomeMessage?,
    onScan: () -> Unit,
    onEnterAddress: () -> Unit,
    onFind: (() -> Unit)? = null,
) {
    MessageScreen(
        title = stringResource(R.string.connect_welcome_title),
        body = stringResource(R.string.connect_welcome_body),
        top = {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                AtrilGlyph(size = 64.dp)
                if (unpairedFrom !=
                    null
                ) {
                    StatusChip(stringResource(R.string.connect_unpaired, unpairedFrom), Tone.Danger)
                }
            }
        },
    ) {
        if (message != null) {
            val text =
                when (message) {
                    WelcomeMessage.ForeignQr -> R.string.error_foreign_qr
                    WelcomeMessage.ScannerUnavailable -> R.string.error_scanner_unavailable
                    WelcomeMessage.ScannerFailed -> R.string.error_scanner_failed
                }
            InlineNotice(stringResource(text), Tone.Warning)
            Spacer(Modifier.height(12.dp))
        }
        AtrilPrimaryButton(stringResource(R.string.action_scan_qr), onScan, Modifier.fillMaxWidth())
        AtrilSecondaryButton(stringResource(R.string.action_enter_address), onEnterAddress, Modifier.fillMaxWidth())
        if (onFind != null) AtrilSecondaryButton(stringResource(R.string.action_find), onFind, Modifier.fillMaxWidth())
    }
}

@Composable
fun AddressScreen(
    state: PairingUiState,
    onSubmit: (address: String, code: String) -> Unit,
    onBack: () -> Unit,
    autoFocus: Boolean = true,
    found: FoundHost? = null,
    scannerUnavailable: Boolean = false,
) {
    val address = rememberTextFieldState(found?.let { "${it.address}:${it.port}" }.orEmpty())
    val code = rememberTextFieldState()
    val pairing = state is PairingUiState.Pairing
    val failed = state as? PairingUiState.Failed
    LaunchedEffect(failed) {
        if (failed?.error == PairingError.InvalidCode) code.clearText()
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) { if (autoFocus) focus.requestFocus() }
    val latestSubmit by rememberUpdatedState(onSubmit)
    val latestPairing by rememberUpdatedState(pairing)
    LaunchedEffect(code) {
        var previous = code.text.length
        snapshotFlow { code.text.toString() }.collect { digits ->
            if (digits.length == CODE_LENGTH && previous < CODE_LENGTH &&
                !latestPairing
            ) {
                latestSubmit(address.text.toString(), digits)
            }
            previous = digits.length
        }
    }
    val submit = {
        if (code.text.length == CODE_LENGTH &&
            !pairing
        ) {
            onSubmit(address.text.toString(), code.text.toString())
        }
    }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(AtrilTheme.colors.background)
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(24.dp)) {
            if (scannerUnavailable) {
                InlineNotice(stringResource(R.string.error_scanner_unavailable), Tone.Warning)
                Spacer(Modifier.height(16.dp))
            }
            Text(
                stringResource(if (found == null) R.string.connect_address_title else R.string.code_title),
                style = MaterialTheme.typography.headlineMedium,
                color = AtrilTheme.colors.textPrimary,
            )
            if (found != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.code_body, found.name),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AtrilTheme.colors.textSecondary,
                )
            }
            Spacer(Modifier.height(24.dp))
            val invalidAddress = failed?.error == PairingError.InvalidAddress
            if (found == null) {
                OutlinedTextField(
                    state = address,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    enabled = !pairing,
                    label = { Text(stringResource(R.string.connect_address_label)) },
                    supportingText = {
                        Text(
                            stringResource(
                                if (invalidAddress) R.string.connect_address_invalid else R.string.connect_address_help,
                            ),
                        )
                    },
                    isError = invalidAddress,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    inputTransformation = InputTransformation.maxLengthTrim(MAX_ADDRESS).then(AddressCharacters),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                state = code,
                modifier =
                    if (found ==
                        null
                    ) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth().focusRequester(focus)
                    },
                enabled = !pairing,
                label = { Text(stringResource(R.string.connect_code_label)) },
                supportingText = { Text(stringResource(R.string.connect_code_help)) },
                isError = failed?.error == PairingError.InvalidCode,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.headlineSmall,
                inputTransformation = InputTransformation.maxLengthTrim(CODE_LENGTH).then(CodeDigits),
                outputTransformation = GroupedCode,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
            )
            Spacer(Modifier.height(16.dp))
            when {
                pairing -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AtrilGlyph(size = 32.dp)
                        Spacer(Modifier.padding(start = 12.dp))
                        Text(
                            stringResource(R.string.connect_pairing_generic),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AtrilTheme.colors.textPrimary,
                        )
                    }
                }

                failed != null && failed.error != PairingError.InvalidAddress -> {
                    InlineNotice(pairingErrorText(failed), Tone.Danger)
                }
            }
            Spacer(Modifier.height(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AtrilPrimaryButton(
                    stringResource(R.string.action_connect),
                    { submit() },
                    Modifier.fillMaxWidth(),
                    enabled = code.text.length == CODE_LENGTH && !pairing,
                )
                AtrilSecondaryButton(stringResource(R.string.action_back), onBack, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun PairingScreen(
    state: PairingUiState,
    hostName: String,
    onScanAgain: () -> Unit,
    onEnterAddress: () -> Unit,
    onBack: () -> Unit,
) {
    when (state) {
        is PairingUiState.Failed -> {
            MessageScreen(title = pairingErrorText(state), top = { StatusDot(Tone.Danger, size = 16.dp) }) {
                AtrilPrimaryButton(stringResource(R.string.action_scan_again), onScanAgain, Modifier.fillMaxWidth())
                AtrilSecondaryButton(
                    stringResource(R.string.action_enter_address),
                    onEnterAddress,
                    Modifier.fillMaxWidth(),
                )
                AtrilSecondaryButton(stringResource(R.string.action_back), onBack, Modifier.fillMaxWidth())
            }
        }

        else -> {
            MessageScreen(title = stringResource(R.string.connect_pairing, state.hostNameOr(hostName)), top = {
                AtrilGlyph(size = 48.dp)
            })
        }
    }
}

private fun PairingUiState.hostNameOr(fallback: String): String =
    (this as? PairingUiState.Pairing)?.hostName ?: fallback

@Composable
fun pairingErrorText(state: PairingUiState.Failed): String =
    when (state.error) {
        PairingError.InvalidAddress -> {
            stringResource(R.string.connect_address_invalid)
        }

        PairingError.InvalidCode -> {
            stringResource(R.string.error_invalid_code)
        }

        PairingError.TooManyAttempts -> {
            stringResource(
                R.string.error_too_many_attempts,
                countdown(state.retryAfterSeconds ?: 0),
            )
        }

        PairingError.Unreachable -> {
            stringResource(R.string.error_unreachable)
        }

        PairingError.ForbiddenNetwork -> {
            stringResource(R.string.error_forbidden_network)
        }

        PairingError.Incompatible -> {
            stringResource(R.string.error_incompatible)
        }

        PairingError.Failed -> {
            stringResource(R.string.error_failed)
        }
    }

@Composable
private fun countdown(seconds: Int): String {
    val until = remember(seconds) { SystemClock.elapsedRealtime() + seconds * MILLIS }
    val remaining by produceState(seconds.toLong(), until) {
        while (value > 0) {
            delay(MILLIS)
            value = ((until - SystemClock.elapsedRealtime() + MILLIS - 1) / MILLIS).coerceAtLeast(0)
        }
    }
    return "${remaining / SECONDS_PER_MINUTE}:${(remaining % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
}

@Composable
fun ReplaceHostDialog(
    newHost: String,
    currentHost: String,
    address: String,
    sameHost: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtrilTheme.colors.surfaceRaised,
        text = {
            Text(
                if (sameHost) {
                    stringResource(R.string.replace_same_host_question, newHost, address)
                } else {
                    stringResource(R.string.replace_host_question, newHost, currentHost)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = AtrilTheme.colors.textPrimary,
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_confirm_connect)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private object GroupedCode : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (length > GROUP) insert(GROUP, " ")
    }
}

private object CodeDigits : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
    }
}

private object AddressCharacters : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().all { it.isDigit() || it == '.' || it == ':' }) revertAllChanges()
    }
}

private const val CODE_LENGTH = 6
private const val GROUP = 3
private const val MAX_ADDRESS = 21
private const val MILLIS = 1_000L
private const val SECONDS_PER_MINUTE = 60
