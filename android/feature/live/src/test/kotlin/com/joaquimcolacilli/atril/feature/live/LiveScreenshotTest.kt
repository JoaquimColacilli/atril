package com.joaquimcolacilli.atril.feature.live

import androidx.compose.foundation.Image
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.model.ShowStatus
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.testing.DemoSlides
import com.joaquimcolacilli.atril.core.testing.Fixtures
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class LiveScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun utc() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    @Config(qualifiers = PHONE)
    fun clicksPendingPhone() = capture(live("state-running.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun clicksPendingTablet() = capture(live("state-running.json"))

    @Test
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun clicksPendingPhoneLandscape() = capture(live("state-running.json"))

    @Test
    @Config(qualifiers = PHONE)
    fun controlsPhone() = capture(live("state-running.json"), controls = true)

    @Test
    @Config(qualifiers = PHONE)
    fun controlsPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(LARGE_FONT_SCALE)
        capture(live("state-running.json"), controls = true)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun noCapturePhone() = capture(live("state-running-no-capture.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun whiteTablet() = capture(live("state-running.json", ShowStatus.WHITE))

    @Test
    @Config(qualifiers = PHONE)
    fun blackPhone() = capture(live("state-black.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun blackTablet() = capture(live("state-black.json"))

    @Test
    @Config(qualifiers = PHONE)
    fun hiddenPhone() = capture(live("state-hidden-slide.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun hiddenTablet() = capture(live("state-hidden-slide.json"))

    @Test
    @Config(qualifiers = PHONE)
    fun lastPhone() = capture(live("state-last-slide.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun lastTablet() = capture(live("state-last-slide.json"))

    @Test
    @Config(qualifiers = PHONE)
    fun endedPhone() = capture(live("state-ended.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun endedTablet() = capture(live("state-ended.json"))

    @Test
    @Config(qualifiers = PHONE)
    fun reconnectingPhone() = capture(reconnecting())

    @Test
    @Config(qualifiers = TABLET)
    fun reconnectingTablet() = capture(reconnecting())

    @Test
    @Config(qualifiers = PHONE)
    fun imagePendingPhone() = capture(live("state-running-image-pending.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun imagePendingTablet() = capture(live("state-running-image-pending.json"))

    @Test
    @Config(qualifiers = PHONE)
    fun waitingPowerPointPhone() = capture(live("state-powerpoint-not-running.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun waitingPowerPointTablet() = capture(live("state-powerpoint-not-running.json"))

    @Test
    @Config(qualifiers = TABLET)
    fun controlsTablet() = capture(live("state-running.json"), controls = true)

    private fun live(
        fixture: String,
        status: ShowStatus? = null,
    ): LiveUiState =
        LiveReducer().reduce(
            SessionState.Live(
                HOST,
                Endpoint("192.168.0.23", 47900),
                Fixtures.state(fixture).let { snapshot ->
                    if (status ==
                        null
                    ) {
                        snapshot
                    } else {
                        snapshot.copy(show = snapshot.show?.copy(status = status))
                    }
                },
                NOW_MONOTONIC,
                0,
            ),
            NOW_MONOTONIC,
        )

    private fun reconnecting(): LiveUiState =
        LiveReducer().reduce(
            SessionState.Reconnecting(HOST, Fixtures.state("state-running.json"), 0, 0),
            RECONNECTING_FOR_MILLIS,
        )

    private fun capture(
        state: LiveUiState,
        controls: Boolean = false,
    ) {
        compose.setContent {
            AtrilTheme {
                CompositionLocalProvider(
                    LocalSlideImages provides demoImages((state as? LiveUiState.Slides)?.slide?.index ?: 1),
                    LocalLiveClock provides LiveClock({ WALL_NOW }, ticking = false),
                ) {
                    LiveScreen(
                        state,
                        LiveSettings(null, showNext = true, showNotes = true),
                        NoActions,
                        controlsVisible = controls,
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private companion object {
        const val PHONE = "es-rAR-w411dp-h891dp-port-hdpi"
        const val TABLET = "es-rAR-w1280dp-h800dp-land-mdpi"
        const val PHONE_LANDSCAPE = "es-rAR-w891dp-h411dp-land-hdpi"
        const val LARGE_FONT_SCALE = 2f
        const val NOW_MONOTONIC = 100_000L
        const val RECONNECTING_FOR_MILLIS = 5_000L
        const val WALL_NOW = 1_795_977_735_000L
        val HOST = PairedHost("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", listOf("192.168.0.23"), 47900, "atk_token")

        val NoActions = LiveActions({}, {}, {}, {}, { _, _ -> }, {}, {}, {})

        fun demoImages(index: Int): SlideImages =
            SlideImages(
                image = { _, path, modifier, _, onSuccess ->
                    val bitmap =
                        remember(path) {
                            (
                                if (path.startsWith(
                                        "/v1/live/",
                                    )
                                ) {
                                    DemoSlides.partial(index)
                                } else {
                                    DemoSlides.bitmap(path)
                                }
                            ).asImageBitmap()
                        }
                    Image(bitmap, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
                    LaunchedEffect(path) { onSuccess() }
                },
                prefetch = { _, _ -> },
            )
    }
}
