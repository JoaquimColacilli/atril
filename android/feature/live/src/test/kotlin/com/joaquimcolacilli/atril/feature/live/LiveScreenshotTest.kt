package com.joaquimcolacilli.atril.feature.live

import androidx.compose.foundation.Image
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.captureRoboImage
import com.joaquimcolacilli.atril.core.data.LiveSettings
import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.designsystem.AtrilTheme
import com.joaquimcolacilli.atril.core.model.ShowStatus
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.testing.DemoSlides
import com.joaquimcolacilli.atril.core.testing.Fixtures
import org.junit.Assert.assertEquals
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
        ratio: Double? = null,
        notes: String? = null,
    ): LiveUiState {
        val snapshot = Fixtures.state(fixture)
        val show =
            snapshot.show?.let { current ->
                current.copy(
                    status = status ?: current.status,
                    current = if (notes == null) current.current else current.current.copy(notes = notes),
                )
            }
        val presentation = snapshot.presentation?.let { if (ratio == null) it else it.copy(aspectRatio = ratio) }
        return LiveReducer().reduce(
            SessionState.Live(
                HOST,
                Endpoint("192.168.0.23", 47900),
                snapshot.copy(show = show, presentation = presentation),
                NOW_MONOTONIC,
                0,
            ),
            NOW_MONOTONIC,
        )
    }

    private fun reconnecting(): LiveUiState =
        LiveReducer().reduce(
            SessionState.Reconnecting(HOST, Fixtures.state("state-running.json"), 0, 0),
            RECONNECTING_FOR_MILLIS,
        )

    @Test
    @Config(qualifiers = PHONE)
    fun largeScreenPhone() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Screen, ViewMode.Large))

    @Test
    @Config(qualifiers = TABLET)
    fun largeScreenTablet() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Screen, ViewMode.Large))

    @Test
    @Config(qualifiers = PHONE)
    fun largeFullPhone() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large))

    @Test
    @Config(qualifiers = TABLET)
    fun largeFullTablet() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large))

    @Test
    @Config(qualifiers = PHONE)
    fun expandedScreenPhone() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Screen, ViewMode.Expanded))

    @Test
    @Config(qualifiers = TABLET)
    fun expandedScreenTablet() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Screen, ViewMode.Expanded))

    @Test
    @Config(qualifiers = PHONE)
    fun expandedFullPhone() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))

    @Test
    @Config(qualifiers = TABLET)
    fun expandedFullTablet() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))

    @Test
    @Config(qualifiers = TABLET)
    fun expandedReconnectingTablet() =
        capture(reconnecting(), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))

    @Test
    @Config(qualifiers = TABLET)
    fun onlyTheSelectorTouchedLastIsMarked() {
        show(live("state-running.json"), ViewState.Default)

        val even = compose.onAllNodesWithContentDescription("Mitad y mitad")
        even[0].assertIsNotSelected()
        even[1].assertIsSelected()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun eachSelectorChoosesForItsOwnPanel() {
        val chosen = mutableListOf<Pair<ViewPanel, ViewMode>>()
        show(
            live("state-running.json"),
            ViewState.Default,
            NoActions.copy(onChooseView = { panel, mode ->
                chosen +=
                    panel to mode
            }),
        )

        compose.onAllNodesWithContentDescription("Agrandar este panel")[0].performClick()
        compose.onAllNodesWithContentDescription("Ampliar a toda la pantalla")[1].performClick()

        assertEquals(listOf(ViewPanel.Screen to ViewMode.Large, ViewPanel.Full to ViewMode.Expanded), chosen)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun theExpandedViewShowsSalirAndLeavesWithIt() {
        var exits = 0
        show(
            live(
                "state-running.json",
            ),
            ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded),
            NoActions.copy(onExitExpanded = {
                exits++
            }),
        )

        compose.onNodeWithContentDescription("Salir de la vista ampliada").assertIsDisplayed().performClick()

        assertEquals(1, exits)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun largeFullPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(LARGE_FONT_SCALE)
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large))
    }

    @Test
    @Config(qualifiers = PHONE)
    fun expandedFullPhoneLargeFont() {
        RuntimeEnvironment.setFontScale(LARGE_FONT_SCALE)
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))
    }

    @Test
    @Config(qualifiers = PHONE)
    fun aLongPressShowsTheControlsOutsideTheExpandedView() {
        show(live("state-running.json"), ViewState.Default)

        compose.onRoot().performTouchInput { longClick(center, durationMillis = LONG_PRESS_MILLIS) }

        compose.onNodeWithText("Ajustes").assertExists()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun aLongPressOnTheExpandedViewKeepsSalirVisible() {
        show(live("state-running.json"), ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))

        compose.onRoot().performTouchInput { longClick(center, durationMillis = LONG_PRESS_MILLIS) }

        compose.onNodeWithText("Ajustes").assertDoesNotExist()
        compose.onNodeWithContentDescription("Salir de la vista ampliada").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun evenTabletFourByThree() = capture(live("state-running.json", ratio = FOUR_BY_THREE))

    @Test
    @Config(qualifiers = TABLET)
    fun largeFullTabletFourByThreeLongNotes() =
        capture(
            live("state-running.json", ratio = FOUR_BY_THREE, notes = LONG_NOTES),
            view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large),
        )

    @Test
    @Config(qualifiers = TABLET)
    fun largeScreenTabletFourByThree() =
        capture(
            live("state-running.json", ratio = FOUR_BY_THREE),
            view = ViewState.Default.choose(ViewPanel.Screen, ViewMode.Large),
        )

    @Test
    @Config(qualifiers = TABLET)
    fun largeFullTabletLongNotes() =
        capture(
            live("state-running.json", notes = LONG_NOTES),
            view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large),
        )

    @Test
    @Config(qualifiers = TABLET_PORTRAIT)
    fun evenTabletPortrait() = capture(live("state-running.json"))

    @Test
    @Config(qualifiers = TABLET_PORTRAIT)
    fun largeFullTabletPortrait() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large))

    @Test
    @Config(qualifiers = TABLET_PORTRAIT)
    fun largeScreenTabletPortraitFourByThree() =
        capture(
            live("state-running.json", ratio = FOUR_BY_THREE, notes = LONG_NOTES),
            view = ViewState.Default.choose(ViewPanel.Screen, ViewMode.Large),
        )

    @Test
    @Config(qualifiers = TABLET_PORTRAIT)
    fun expandedFullTabletPortraitFourByThree() =
        capture(
            live("state-running.json", ratio = FOUR_BY_THREE),
            view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded),
        )

    @Test
    @Config(qualifiers = PHONE)
    fun largeFullPhoneFourByThree() =
        capture(
            live("state-running.json", ratio = FOUR_BY_THREE, notes = LONG_NOTES),
            view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large),
        )

    @Test
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun largeFullPhoneLandscape() =
        capture(live("state-running.json"), view = ViewState.Default.choose(ViewPanel.Full, ViewMode.Large))

    @Test
    @Config(qualifiers = TABLET)
    fun zoomedTablet() {
        show(live("state-running.json"), ViewState.Default.choose(ViewPanel.Full, ViewMode.Large))
        press("Acercar", times = 2)
        press("Mover abajo")

        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun zoomedPhone() {
        show(live("state-running.json"), ViewState.Default)
        press("Acercar")

        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun zoomedExpandedTablet() {
        show(live("state-running.json"), ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))
        press("Acercar", times = 2)
        press("Mover a la derecha")

        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun theZoomGoesInStepsAndShowsTheArrowsOnlyWhenZoomed() {
        show(live("state-running.json"), ViewState.Default)

        compose.onNodeWithText("1×").assertIsDisplayed()
        compose.onNodeWithContentDescription("Alejar").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Mover arriba").assertDoesNotExist()
        zoomIn(times = 1)
        compose.onNodeWithText("1,5×").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mover arriba").assertIsDisplayed()
        zoomIn(times = 3)
        compose.onNodeWithText("3×").assertIsDisplayed()
        compose.onNodeWithContentDescription("Acercar").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Restablecer zoom").performClick()
        compose.onNodeWithText("1×").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mover arriba").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun holdingAnArrowKeepsMovingUntilTheEdgeWithoutShowingTheControls() {
        show(live("state-running.json"), ViewState.Default)
        zoomIn(times = 1)

        compose
            .onNodeWithContentDescription("Mover abajo")
            .performTouchInput { longClick(center, durationMillis = HOLD_MILLIS) }

        compose.onNodeWithContentDescription("Mover abajo").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Mover arriba").assertIsEnabled()
        compose.onNodeWithText("Ajustes").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun theExpandedViewHasItsOwnZoomControls() {
        show(live("state-running.json"), ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))

        compose.onNodeWithContentDescription("Acercar").performClick()

        compose.onNodeWithText("1,5×").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mover a la izquierda").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun theControlsBarHasNoLetterButtons() {
        show(live("state-running.json"), ViewState.Default, controls = true)

        compose.onNodeWithText("Letra −").assertDoesNotExist()
        compose.onNodeWithText("Letra +").assertDoesNotExist()
        compose.onNodeWithText("Ajustes").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun notesHiddenPhone() {
        show(
            live("state-running.json"),
            ViewState.Default,
            settings = LiveSettings(null, showNext = true, showNotes = false),
        )

        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun endedZoomedTablet() {
        show(live("state-ended.json"), ViewState.Default.choose(ViewPanel.Screen, ViewMode.Large))
        press("Acercar", times = 4)
        press("Mover a la derecha", times = 5)
        press("Mover abajo", times = 5)

        compose.onNodeWithText("Terminó la presentación").assertIsDisplayed()
        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun theExpandedBarKeepsAcercarInPlaceWhenTheArrowsAppear() {
        show(live("state-running.json"), ViewState.Default.choose(ViewPanel.Full, ViewMode.Expanded))
        val before = compose.onNodeWithContentDescription("Acercar").getUnclippedBoundsInRoot()

        compose.onNodeWithContentDescription("Acercar").performClick()

        assertEquals(before, compose.onNodeWithContentDescription("Acercar").getUnclippedBoundsInRoot())
        compose.onNodeWithContentDescription("Mover arriba").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun aHoldThatSlidesOffTheArrowDoesNotSwallowTheNextTap() {
        show(live("state-running.json"), ViewState.Default)
        zoomIn(times = 1)

        compose.onNodeWithContentDescription("Mover abajo").performTouchInput {
            down(center)
            advanceEventTime(PARTIAL_HOLD_MILLIS)
            moveTo(Offset(-width.toFloat(), center.y))
            up()
        }
        compose.onNodeWithContentDescription("Mover abajo").performClick()

        compose.onNodeWithContentDescription("Mover abajo").assertIsNotEnabled()
    }

    private fun zoomIn(times: Int) {
        repeat(times) { compose.onNodeWithContentDescription("Acercar").performClick() }
    }

    private fun press(
        description: String,
        times: Int = 1,
    ) {
        repeat(
            times,
        ) { compose.onNodeWithContentDescription(description).performSemanticsAction(SemanticsActions.OnClick) }
    }

    private fun show(
        state: LiveUiState,
        view: ViewState,
        actions: LiveActions = NoActions,
        controls: Boolean = false,
        settings: LiveSettings = LiveSettings(null, showNext = true, showNotes = true),
    ) {
        val slide = (state as? LiveUiState.Slides)?.slide
        val wide = (slide?.aspectRatio ?: WIDE) > SQUARE_ENOUGH
        compose.setContent {
            AtrilTheme {
                CompositionLocalProvider(
                    LocalSlideImages provides demoImages(slide?.index ?: 1, wide),
                    LocalLiveClock provides LiveClock({ WALL_NOW }, ticking = false),
                ) {
                    LiveScreen(
                        state,
                        settings,
                        actions,
                        controlsVisible = controls,
                        view = view,
                    )
                }
            }
        }
    }

    private fun capture(
        state: LiveUiState,
        controls: Boolean = false,
        view: ViewState = ViewState.Default,
    ) {
        show(state, view, controls = controls)
        compose.onRoot().captureRoboImage()
    }

    private companion object {
        const val PHONE = "es-rAR-w411dp-h891dp-port-hdpi"
        const val TABLET = "es-rAR-w1280dp-h800dp-land-mdpi"
        const val PHONE_LANDSCAPE = "es-rAR-w891dp-h411dp-land-hdpi"
        const val TABLET_PORTRAIT = "es-rAR-w800dp-h1280dp-port-mdpi"
        const val FOUR_BY_THREE = 1.3333
        const val WIDE = 1.7778f
        const val SQUARE_ENOUGH = 1.5f
        const val HOLD_MILLIS = 1_500L
        const val PARTIAL_HOLD_MILLIS = 500L
        const val LONG_NOTES =
            "Invitar a ponerse de pie.\nOración breve, sin apuro.\nLeer Juan 3:16 despacio.\n" +
                "Pausa antes de la pregunta.\nContar la anécdota del puente.\nVolver al texto.\n" +
                "Segundo punto: la gracia no se gana.\nCitar Efesios 2:8-9.\nPreguntar quién quiere orar.\n" +
                "Anunciar la cena del sábado.\nRecordar la colecta.\nCerrar con la bendición."
        const val LARGE_FONT_SCALE = 2f
        const val LONG_PRESS_MILLIS = 2_000L
        const val NOW_MONOTONIC = 100_000L
        const val RECONNECTING_FOR_MILLIS = 5_000L
        const val WALL_NOW = 1_795_977_735_000L
        val HOST = PairedHost("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", listOf("192.168.0.23"), 47900, "atk_token")

        val NoActions = LiveActions({}, {}, {}, {}, {}, {}, {}, { _, _ -> }, {})

        fun demoImages(
            index: Int,
            wide: Boolean,
        ): SlideImages =
            SlideImages(
                image = { _, path, modifier, _, onSuccess ->
                    val bitmap =
                        remember(path) {
                            (
                                if (path.startsWith("/v1/live/")) {
                                    DemoSlides.partial(index, wide)
                                } else {
                                    DemoSlides.bitmap(path, wide)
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
