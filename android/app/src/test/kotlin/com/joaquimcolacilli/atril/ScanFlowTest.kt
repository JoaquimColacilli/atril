package com.joaquimcolacilli.atril

import android.app.Application
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.joaquimcolacilli.atril.feature.connect.LocalNetworkAccess
import com.joaquimcolacilli.atril.feature.connect.PlayServicesQrScanner
import com.joaquimcolacilli.atril.feature.connect.QrScan
import com.joaquimcolacilli.atril.feature.connect.QrScanner
import com.joaquimcolacilli.atril.feature.connect.QrScanners
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], qualifiers = "w411dp-h891dp-port")
class ScanFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val host = FakeAtrilHost()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun grantLocalNetwork() {
        shadowOf(
            ApplicationProvider.getApplicationContext<Application>(),
        ).grantPermissions(LocalNetworkAccess.PERMISSION)
    }

    @After
    fun tearDown() {
        scenario?.close()
        host.close()
        QrScanners.factory = ::PlayServicesQrScanner
    }

    @Test
    fun anAtrilCodePairs() {
        scan { QrScan.Scanned(host.link) }

        compose.waitUntilAtLeastOneExists(hasContentDescription("Diapositiva 6 de 23"), TIMEOUT_MILLIS)
    }

    @Test
    fun cancellingStaysOnTheWelcomeWithoutMessages() {
        scan { QrScan.Cancelled }

        compose.waitForIdle()
        compose.onNodeWithText("Escanear el código QR").assertExists()
        compose.onNodeWithText("Este código QR no es de Atril.").assertDoesNotExist()
        compose.onNodeWithText(FAILED, substring = true).assertDoesNotExist()
    }

    @Test
    fun anUnavailableScannerOpensTheManualEntry() {
        scan { QrScan.Unavailable }

        compose.waitUntilExactlyOneExists(hasText(UNAVAILABLE, substring = true), TIMEOUT_MILLIS)
        compose.onNodeWithText("Código").assertExists()
    }

    @Test
    fun aScannerErrorShowsAMessage() {
        scan { QrScan.Failed(IllegalStateException("MlKitContext has not been initialized")) }

        compose.waitUntilExactlyOneExists(hasText(FAILED, substring = true), TIMEOUT_MILLIS)
    }

    @Test
    fun aScannerThatThrowsShowsAMessage() {
        scan { throw IllegalStateException("boom") }

        compose.waitUntilExactlyOneExists(hasText(FAILED, substring = true), TIMEOUT_MILLIS)
    }

    @Test
    fun aSecondTapWhileTheScannerIsOpenDoesNotOpenAnother() {
        val opened = AtomicInteger()
        val release = CompletableDeferred<QrScan>()
        scan {
            opened.incrementAndGet()
            release.await()
        }
        compose.onNodeWithText("Escanear el código QR").performClick()
        compose.waitForIdle()
        release.complete(QrScan.Cancelled)
        compose.waitForIdle()

        assertEquals(1, opened.get())
        compose.onNodeWithText(FAILED, substring = true).assertDoesNotExist()
    }

    @Test
    fun aCodeThatIsNotFromAtrilShowsAMessage() {
        scan { QrScan.Scanned("https://example.com/menu") }

        compose.waitUntilExactlyOneExists(hasText("Este código QR no es de Atril."), TIMEOUT_MILLIS)
    }

    private fun scan(result: suspend () -> QrScan) {
        QrScanners.factory = { QrScanner { result() } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntilExactlyOneExists(hasText("Escanear el código QR"), TIMEOUT_MILLIS)
        compose.onNodeWithText("Escanear el código QR").performClick()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000L
        const val FAILED = "No se pudo abrir el lector de QR"
        const val UNAVAILABLE = "El lector de QR no está disponible"
    }
}
