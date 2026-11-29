package com.joaquimcolacilli.atril.feature.connect

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class ConnectScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = PHONE)
    fun welcomePhone() = capture { WelcomeScreen(null, null, {}, {}, onFind = {}) }

    @Test
    @Config(qualifiers = TABLET)
    fun welcomeTablet() = capture { WelcomeScreen(null, null, {}, {}, onFind = {}) }

    @Test
    @Config(qualifiers = PHONE)
    fun welcomeUnpairedWithForeignQrPhone() =
        capture {
            WelcomeScreen("Notebook Iglesia", WelcomeMessage.ForeignQr, {}, {}, onFind = {})
        }

    @Test
    @Config(qualifiers = PHONE)
    fun codePhone() = capture { AddressScreen(PairingUiState.Idle, { _, _ -> }, {}, autoFocus = false) }

    @Test
    @Config(qualifiers = TABLET)
    fun codeTablet() = capture { AddressScreen(PairingUiState.Idle, { _, _ -> }, {}, autoFocus = false) }

    @Test
    @Config(qualifiers = PHONE)
    fun wrongCodePhone() =
        capture {
            AddressScreen(PairingUiState.Failed(PairingError.InvalidCode), { _, _ -> }, {}, autoFocus = false)
        }

    @Test
    @Config(qualifiers = PHONE)
    fun pairingPhone() =
        capture {
            PairingScreen(PairingUiState.Pairing("Notebook Iglesia"), "Notebook Iglesia", {}, {}, {})
        }

    private fun capture(content: @Composable () -> Unit) {
        compose.setContent { AtrilTheme { content() } }
        compose.onRoot().captureRoboImage()
    }

    private companion object {
        const val PHONE = "es-rAR-w411dp-h891dp-port-hdpi"
        const val TABLET = "es-rAR-w1280dp-h800dp-land-mdpi"
    }
}
