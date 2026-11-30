package com.joaquimcolacilli.atril

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.discovery.DiscoveryFailure
import com.joaquimcolacilli.atril.core.discovery.FoundHost
import com.joaquimcolacilli.atril.core.model.PairingLink
import com.joaquimcolacilli.atril.feature.connect.AddressScreen
import com.joaquimcolacilli.atril.feature.connect.ConnectViewModel
import com.joaquimcolacilli.atril.feature.connect.FindScreen
import com.joaquimcolacilli.atril.feature.connect.FindViewModel
import com.joaquimcolacilli.atril.feature.connect.LocalNetworkAccess
import com.joaquimcolacilli.atril.feature.connect.LocalNetworkPermissionScreen
import com.joaquimcolacilli.atril.feature.connect.PairingScreen
import com.joaquimcolacilli.atril.feature.connect.PairingUiState
import com.joaquimcolacilli.atril.feature.connect.QrScan
import com.joaquimcolacilli.atril.feature.connect.QrScanners
import com.joaquimcolacilli.atril.feature.connect.ReplaceHostDialog
import com.joaquimcolacilli.atril.feature.connect.WelcomeMessage
import com.joaquimcolacilli.atril.feature.connect.WelcomeScreen
import com.joaquimcolacilli.atril.feature.live.LiveRoute
import com.joaquimcolacilli.atril.feature.settings.SettingsRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
sealed interface Screen : NavKey {
    @Serializable
    data object Starting : Screen

    @Serializable
    data class Welcome(
        val unpairedFrom: String? = null,
    ) : Screen

    @Serializable
    data object Address : Screen

    @Serializable
    data class Pairing(
        val link: String,
        val attempt: Long,
    ) : Screen

    @Serializable
    data class Permission(
        val then: AfterPermission,
        val link: String? = null,
        val external: Boolean = false,
    ) : Screen

    @Serializable
    data object Find : Screen

    @Serializable
    data class Code(
        val name: String,
        val hostId: String?,
        val address: String,
        val port: Int,
        val pickerApproved: Boolean,
    ) : Screen

    @Serializable
    data object Live : Screen

    @Serializable
    data object Settings : Screen
}

@Serializable
enum class AfterPermission { Scan, Address, Pair, Find }

@Composable
fun AtrilApp(
    links: StateFlow<String?>,
    onLinkHandled: () -> Unit,
    version: String,
    viewModel: AppViewModel = hiltViewModel(),
) {
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val pairedHost by viewModel.host.collectAsStateWithLifecycle()
    val link by links.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val backStack = rememberNavBackStack(Screen.Starting)
    val scope = rememberCoroutineScope()
    var welcomeMessage by rememberSaveable { mutableStateOf<WelcomeMessage?>(null) }
    var replaceWith by rememberSaveable { mutableStateOf<String?>(null) }
    var scannerUnavailable by rememberSaveable { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    val crashes = remember(context) { CrashLog.of(context) }
    var crashReport by remember { mutableStateOf(crashes.read()) }

    LaunchedEffect(mode) {
        val root =
            when (val current = mode) {
                AppMode.Starting -> Screen.Starting
                is AppMode.Connect -> Screen.Welcome(current.unpairedFrom)
                AppMode.Live -> Screen.Live
            }
        if (backStack.firstOrNull() != root) {
            backStack.clear()
            backStack.add(root)
        }
    }

    fun goBack() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun push(screen: Screen) {
        if (backStack.lastOrNull() == screen) return
        if (backStack.lastOrNull() is Screen.Pairing &&
            screen is Screen.Pairing
        ) {
            backStack.removeAt(backStack.lastIndex)
        }
        backStack.add(screen)
    }

    fun showMessage(message: WelcomeMessage) {
        welcomeMessage = message
        if (backStack.lastOrNull() is Screen.Welcome) return
        if (mode is AppMode.Connect) {
            while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        } else {
            push(Screen.Welcome())
        }
    }

    fun openPairing(
        raw: String,
        external: Boolean = false,
    ) {
        val parsed = runCatching { PairingLink.parse(raw) }.getOrNull()
        if (parsed == null) {
            showMessage(WelcomeMessage.ForeignQr)
            return
        }
        welcomeMessage = null
        val current = pairedHost
        when {
            LocalNetworkAccess.isMissing(context) -> push(Screen.Permission(AfterPermission.Pair, raw, external))
            current != null && !current.revoked && (external || current.id != parsed.hostId) -> replaceWith = raw
            else -> push(Screen.Pairing(raw, System.nanoTime()))
        }
    }

    val scanner = remember(activity) { activity?.let { runCatching { QrScanners.factory(it) }.getOrNull() } }

    fun openAddress() {
        welcomeMessage = null
        scannerUnavailable = false
        push(if (LocalNetworkAccess.isMissing(context)) Screen.Permission(AfterPermission.Address) else Screen.Address)
    }

    fun handleScan(result: QrScan) {
        when (result) {
            is QrScan.Scanned -> {
                result.raw?.let { openPairing(it) } ?: showMessage(WelcomeMessage.ForeignQr)
            }

            QrScan.Cancelled -> {}

            QrScan.Unavailable -> {
                openAddress()
                scannerUnavailable = true
            }

            is QrScan.Failed -> {
                showMessage(WelcomeMessage.ScannerFailed)
            }
        }
    }

    fun startScan() {
        if (scanning) return
        if (LocalNetworkAccess.isMissing(context)) {
            push(Screen.Permission(AfterPermission.Scan))
            return
        }
        welcomeMessage = null
        val current = scanner
        if (current == null) {
            handleScan(QrScan.Unavailable)
            return
        }
        scanning = true
        scope.launch {
            try {
                val result =
                    try {
                        current.scan()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        QrScan.Failed(error)
                    }
                handleScan(result)
            } finally {
                scanning = false
            }
        }
    }

    fun openFindList() {
        push(if (LocalNetworkAccess.isMissing(context)) Screen.Permission(AfterPermission.Find) else Screen.Find)
    }

    fun openCode(
        host: FoundHost,
        pickerApproved: Boolean,
    ) {
        push(Screen.Code(host.name, host.hostId, host.address, host.port, pickerApproved))
    }

    fun startFind() {
        welcomeMessage = null
        if (Build.VERSION.SDK_INT >= PICKER_API) {
            scope.launch {
                try {
                    openCode(viewModel.discovery.pick().first(), pickerApproved = true)
                } catch (_: DiscoveryFailure) {
                    openFindList()
                }
            }
        } else {
            openFindList()
        }
    }

    LaunchedEffect(link, mode) {
        val raw = link
        if (raw != null && mode != AppMode.Starting) {
            onLinkHandled()
            openPairing(raw, external = true)
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { goBack() },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<Screen.Starting> {
                    Box(Modifier.fillMaxSize().background(AtrilTheme.colors.background))
                }
                entry<Screen.Welcome> { key ->
                    WelcomeScreen(
                        key.unpairedFrom,
                        welcomeMessage,
                        onScan = ::startScan,
                        onEnterAddress = ::openAddress,
                        onFind = ::startFind,
                    )
                }
                entry<Screen.Address> {
                    val pairing: ConnectViewModel = hiltViewModel()
                    val state by pairing.state.collectAsStateWithLifecycle()
                    LaunchedEffect(state) {
                        if (state is PairingUiState.Paired && mode == AppMode.Live) goBack()
                    }
                    AddressScreen(
                        state,
                        onSubmit = pairing::pair,
                        onBack = {
                            scannerUnavailable = false
                            goBack()
                        },
                        scannerUnavailable = scannerUnavailable,
                    )
                }
                entry<Screen.Pairing> { key ->
                    val pairing: ConnectViewModel = hiltViewModel()
                    val state by pairing.state.collectAsStateWithLifecycle()
                    val parsed = remember(key) { PairingLink.parse(key.link) }
                    LaunchedEffect(key) {
                        if (parsed != null && pairing.state.value == PairingUiState.Idle) pairing.pair(parsed)
                    }
                    LaunchedEffect(state) {
                        if (state is PairingUiState.Paired && mode == AppMode.Live) goBack()
                    }
                    PairingScreen(
                        state,
                        parsed?.name.orEmpty(),
                        onScanAgain = ::startScan,
                        onEnterAddress = ::openAddress,
                        onBack = ::goBack,
                    )
                }
                entry<Screen.Find> {
                    val find: FindViewModel = hiltViewModel()
                    val state by find.state.collectAsStateWithLifecycle()
                    FindScreen(
                        state,
                        onPick = { host ->
                            backStack.remove(Screen.Find)
                            openCode(host, pickerApproved = false)
                        },
                        onScan = ::startScan,
                        onEnterAddress = ::openAddress,
                        onBack = ::goBack,
                    )
                }
                entry<Screen.Code> { key ->
                    val pairing: ConnectViewModel = hiltViewModel()
                    val state by pairing.state.collectAsStateWithLifecycle()
                    LaunchedEffect(state) {
                        if (state is PairingUiState.Paired && mode == AppMode.Live) goBack()
                    }
                    AddressScreen(
                        state,
                        onSubmit = { address, code -> pairing.pair(address, code, key.pickerApproved) },
                        onBack = ::goBack,
                        found = FoundHost(key.name, key.hostId, key.address, key.port),
                    )
                }
                entry<Screen.Permission> { key ->
                    LocalNetworkPermissionScreen(onGranted = {
                        backStack.remove(key)
                        when (key.then) {
                            AfterPermission.Scan -> startScan()
                            AfterPermission.Address -> openAddress()
                            AfterPermission.Pair -> key.link?.let { openPairing(it, key.external) }
                            AfterPermission.Find -> openFindList()
                        }
                    })
                }
                entry<Screen.Live> {
                    var missing by remember {
                        mutableStateOf(LocalNetworkAccess.isMissing(context) && pairedHost?.pickerApproved != true)
                    }
                    if (missing) {
                        LocalNetworkPermissionScreen(onGranted = { missing = false })
                    } else {
                        LiveRoute(
                            onScanQr = ::startScan,
                            onEnterAddress = ::openAddress,
                            onOpenSettings = { push(Screen.Settings) },
                        )
                    }
                }
                entry<Screen.Settings> {
                    SettingsRoute(version = version, onBack = ::goBack)
                }
            },
    )

    crashReport?.let { report ->
        CrashNotice(
            onCopy = { copyReport(context, report) },
            onDismiss = {
                crashes.clear()
                crashReport = null
            },
        )
    }

    val pendingReplace = replaceWith?.let(PairingLink::parse)
    if (pendingReplace != null) {
        ReplaceHostDialog(
            newHost = pendingReplace.name,
            currentHost = pairedHost?.name.orEmpty(),
            address = pendingReplace.addresses.first(),
            sameHost = pendingReplace.hostId == pairedHost?.id,
            onConfirm = {
                val raw = replaceWith
                replaceWith = null
                if (raw != null) push(Screen.Pairing(raw, System.nanoTime()))
            },
            onDismiss = { replaceWith = null },
        )
    }
}

private const val PICKER_API = 37
