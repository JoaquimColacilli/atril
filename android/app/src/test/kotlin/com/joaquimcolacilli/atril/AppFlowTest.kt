package com.joaquimcolacilli.atril

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.joaquimcolacilli.atril.feature.connect.LocalNetworkAccess
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 26, 30, 34, 37], qualifiers = "w411dp-h891dp-port")
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val host = FakeAtrilHost()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun grantLocalNetwork() {
        val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")
        assumeFalse(windows && Build.VERSION.SDK_INT < Build.VERSION_CODES.O)
        shadowOf(
            ApplicationProvider.getApplicationContext<Application>(),
        ).grantPermissions(LocalNetworkAccess.PERMISSION)
    }

    @After
    fun tearDown() {
        scenario?.close()
        host.close()
    }

    @Test
    fun pairsByDeepLinkFollowsTheShowReconnectsAndUnpairs() {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(host.link))
                .setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        scenario = ActivityScenario.launch(intent)

        awaitSlide(6)
        host.showSlide(7)
        awaitSlide(7)

        host.refuseStreams = true
        host.dropStreams()
        compose.waitUntilExactlyOneExists(hasText("Reconectando con la notebook…"), RECONNECT_TIMEOUT_MILLIS)
        host.refuseStreams = false
        compose.waitUntilDoesNotExist(hasText("Reconectando con la notebook…"), RECONNECT_TIMEOUT_MILLIS)
        awaitSlide(7)

        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
            .performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Ajustes").performClick()
        compose.waitUntilExactlyOneExists(hasText("Desvincular"), STEP_TIMEOUT_MILLIS)
        compose.onNodeWithText("Desvincular").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasText("Conectá esta tablet con la notebook"), STEP_TIMEOUT_MILLIS)
        assertTrue(host.unpaired.get())
    }

    @Test
    fun pairsByAddressAndCode() {
        scenario = ActivityScenario.launch(MainActivity::class.java)

        compose.waitUntilExactlyOneExists(hasText("Ingresar la dirección"), STEP_TIMEOUT_MILLIS)
        compose.onNodeWithText("Ingresar la dirección").performClick()
        compose.waitUntilExactlyOneExists(hasText("Dirección"), STEP_TIMEOUT_MILLIS)
        compose.onNodeWithText("Dirección").performTextInput("127.0.0.1:${host.port}")
        compose.onNodeWithText("Código").performTextInput("111111")
        compose.waitUntilExactlyOneExists(hasText("Ese código no sirve", substring = true), STEP_TIMEOUT_MILLIS)
        compose.onNodeWithText("Código").performTextInput(FakeAtrilHost.CODE)

        awaitSlide(6)
    }

    private fun awaitSlide(position: Int) {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Diapositiva $position de 23"), STEP_TIMEOUT_MILLIS)
    }

    private companion object {
        const val STEP_TIMEOUT_MILLIS = 15_000L
        const val RECONNECT_TIMEOUT_MILLIS = 20_000L
    }
}
