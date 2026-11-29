package com.joaquimcolacilli.atril.feature.live

import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.model.PowerPointStatus
import com.joaquimcolacilli.atril.core.model.ShowStatus
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveReducerTest {
    private val reducer = LiveReducer()

    @Test
    fun startingIsLoading() {
        assertEquals(LiveUiState.Loading, reducer.reduce(SessionState.Starting, 0))
    }

    @Test
    fun connectingShowsTheNotebookForFifteenSecondsThenNotFound() {
        val connecting = SessionState.Connecting(HOST, sinceMillis = 1_000)

        assertEquals(LiveUiState.Connecting("Notebook Iglesia"), reducer.reduce(connecting, 15_999))
        assertEquals(LiveUiState.NotFound("Notebook Iglesia"), reducer.reduce(connecting, 16_000))
    }

    @Test
    fun runningShowsCounterClicksNotesAndNext() {
        val state = slides(live(state("state-running.json")))

        assertEquals(
            SlideContent(
                presentationId = "p_8f2a6c1d9e4b7a30",
                aspectRatio = 1.7778f,
                index = 6,
                image = "/v1/presentations/p_8f2a6c1d9e4b7a30/slides/6.png",
                position = 6,
                total = 23,
                clicksRemaining = 2,
                notes =
                    "Leer Juan 3:16 despacio.\n" +
                        "Pausa antes de la pregunta: ¿qué significa \"de tal manera\"?\n" +
                        "• Contar la anécdota del puente.",
                next = NextContent.Slide(8, "/v1/presentations/p_8f2a6c1d9e4b7a30/slides/8.png"),
                projection = Projection.Normal,
                paused = false,
                hidden = false,
                powerPointBusy = false,
                ended = null,
                live = LiveView.Capture("/v1/live/c_5b1e9a3f0c7d2e48.jpg"),
            ),
            state.slide,
        )
        assertEquals(
            TopBar("Notebook Iglesia", Connection.Live, startedAtHostMillis = 1_795_975_800_000, clockOffsetMillis = 0),
            state.bar,
        )
    }

    @Test
    fun withoutACaptureTheLiveViewIsUnavailable() {
        val slide = slides(live(state("state-running-no-capture.json"))).slide

        assertEquals(LiveView.Unavailable, slide.live)
        assertEquals("/v1/presentations/p_8f2a6c1d9e4b7a30/slides/6.png", slide.image)
    }

    @Test
    fun blackAndWhiteShowOnTheLiveViewWhileTheFullSlideStays() {
        val black = slides(live(state("state-black.json"))).slide
        val white = slides(live(withStatus(state("state-running.json"), ShowStatus.WHITE))).slide

        assertEquals(LiveView.Black, black.live)
        assertTrue(black.image != null)
        assertEquals(LiveView.White, white.live)
        assertEquals("/v1/presentations/p_8f2a6c1d9e4b7a30/slides/6.png", white.image)
    }

    @Test
    fun anEndedShowHasNoLiveView() {
        assertEquals(LiveView.Unavailable, slides(live(state("state-ended.json"))).slide.live)
    }

    @Test
    fun hiddenSlideHasNoPosition() {
        val slide = slides(live(state("state-hidden-slide.json"))).slide

        assertTrue(slide.hidden)
        assertNull(slide.position)
        assertEquals(0, slide.clicksRemaining)
    }

    @Test
    fun blackAndWhiteKeepTheSlideBehindTheNotice() {
        assertEquals(Projection.Black, slides(live(state("state-black.json"))).slide.projection)
        assertEquals(
            Projection.White,
            slides(live(withStatus(state("state-running.json"), ShowStatus.WHITE))).slide.projection,
        )
    }

    @Test
    fun pausedIsAChipOverTheRunningSlide() {
        val slide = slides(live(withStatus(state("state-running.json"), ShowStatus.PAUSED))).slide

        assertTrue(slide.paused)
        assertEquals(Projection.Normal, slide.projection)
    }

    @Test
    fun lastSlideSaysItIsTheLastAndLoopShowsTheFirst() {
        assertEquals(NextContent.Last, slides(live(state("state-last-slide.json"))).slide.next)
        assertEquals(1, (slides(live(state("state-loop-last.json"))).slide.next as NextContent.Slide).index)
    }

    @Test
    fun pendingImageKeepsTheSlideWithoutImage() {
        val slide = slides(live(state("state-running-image-pending.json"))).slide

        assertNull(slide.image)
    }

    @Test
    fun endedStatusShowsTheEndOverTheLastSlideWithoutTimer() {
        val state = slides(live(state("state-ended.json")))

        assertEquals(EndReason.ShowEnded, state.slide.ended)
        assertEquals(24, state.slide.index)
        assertNull(state.bar.startedAtHostMillis)
    }

    @Test
    fun showThatDisappearsWithTheSamePresentationIsEnded() {
        reducer.reduce(live(state("state-running.json")), 0)

        val state = slides(reducer.reduce(live(state("state-waiting-show.json")), 0))

        assertEquals(EndReason.ShowEnded, state.slide.ended)
        assertEquals(6, state.slide.index)
    }

    @Test
    fun powerPointClosedAfterAShowSaysSo() {
        reducer.reduce(live(state("state-running.json")), 0)

        val state = slides(reducer.reduce(live(state("state-powerpoint-not-running.json")), 0))

        assertEquals(EndReason.PowerPointClosed, state.slide.ended)
        assertEquals(6, state.slide.index)
    }

    @Test
    fun endStaysUntilAnotherShowStarts() {
        reducer.reduce(live(state("state-running.json")), 0)
        reducer.reduce(live(state("state-waiting-show.json")), 0)

        val state = slides(reducer.reduce(live(state("state-hidden-slide.json")), 0))

        assertNull(state.slide.ended)
        assertEquals(7, state.slide.index)
    }

    @Test
    fun anotherPresentationClearsTheEnd() {
        reducer.reduce(live(state("state-running.json")), 0)
        reducer.reduce(live(state("state-waiting-show.json")), 0)
        val other =
            state("state-waiting-show.json").let {
                it.copy(presentation = it.presentation?.copy(id = "p_0000000000000001", title = "Otra"))
            }

        val state = reducer.reduce(live(other), 0)

        assertEquals(
            LiveUiState.Waiting(TopBar("Notebook Iglesia", Connection.Live, null, 0), WaitReason.Show, "Otra"),
            state,
        )
    }

    @Test
    fun withoutPowerPointWaitsForIt() {
        val state = reducer.reduce(live(state("state-powerpoint-not-running.json")), 0)

        assertEquals(WaitReason.PowerPoint, (state as LiveUiState.Waiting).reason)
    }

    @Test
    fun presentationWithoutShowWaitsWithItsTitle() {
        val state = reducer.reduce(live(state("state-waiting-show.json")), 0)

        assertEquals(
            LiveUiState.Waiting(
                TopBar("Notebook Iglesia", Connection.Live, null, 0),
                WaitReason.Show,
                "Domingo 30 de noviembre",
            ),
            state,
        )
    }

    @Test
    fun busyForThreeSecondsShowsTheChipAndKeepsTheSlide() {
        val busy = live(state("state-running.json").copy(powerPoint = PowerPointStatus.BUSY))

        assertFalse(slides(reducer.reduce(busy, 10_000)).slide.powerPointBusy)
        assertFalse(slides(reducer.reduce(busy, 12_999)).slide.powerPointBusy)
        assertTrue(slides(reducer.reduce(busy, 13_000)).slide.powerPointBusy)
        assertFalse(slides(reducer.reduce(live(state("state-running.json")), 14_000)).slide.powerPointBusy)
    }

    @Test
    fun busyWithoutShowKeepsTheLastSlide() {
        reducer.reduce(live(state("state-running.json")), 0)
        val busy = state("state-waiting-show.json").copy(powerPoint = PowerPointStatus.BUSY)

        val slide = slides(reducer.reduce(live(busy), 0)).slide

        assertNull(slide.ended)
        assertEquals(6, slide.index)
    }

    @Test
    fun twentySecondsWithoutBytesIsUnstable() {
        val session = live(state("state-running.json"), lastEventMillis = 5_000)

        assertEquals(Connection.Live, slides(reducer.reduce(session, 24_999)).bar.connection)
        assertEquals(Connection.Unstable, slides(reducer.reduce(session, 25_000)).bar.connection)
    }

    @Test
    fun reconnectingShowsTheDotFirstThenTheBannerAndLaterTheLongerText() {
        val session =
            SessionState.Reconnecting(
                HOST,
                state("state-running.json"),
                sinceMillis = 1_000,
                clockOffsetMillis = 250,
            )

        assertEquals(Connection.Reconnecting(null), slides(reducer.reduce(session, 3_999)).bar.connection)
        assertEquals(
            Connection.Reconnecting(ReconnectNotice.Trying),
            slides(reducer.reduce(session, 4_000)).bar.connection,
        )
        assertEquals(
            Connection.Reconnecting(ReconnectNotice.StillTrying),
            slides(reducer.reduce(session, 61_000)).bar.connection,
        )
        assertEquals(250, slides(reducer.reduce(session, 61_000)).bar.clockOffsetMillis)
        assertEquals(6, slides(reducer.reduce(session, 61_000)).slide.index)
    }

    @Test
    fun reconnectingWithoutAShowKeepsTheWaitingScreen() {
        val session =
            SessionState.Reconnecting(
                HOST,
                state("state-waiting-show.json"),
                sinceMillis = 0,
                clockOffsetMillis = 0,
            )

        val state = reducer.reduce(session, 5_000) as LiveUiState.Waiting

        assertEquals(Connection.Reconnecting(ReconnectNotice.Trying), state.bar.connection)
        assertEquals(WaitReason.Show, state.reason)
    }

    @Test
    fun unpairedDuringAShowKeepsTheSlideWithTheNotice() {
        val state = slides(reducer.reduce(SessionState.Unauthorized(HOST, state("state-running.json")), 0))

        assertEquals(Connection.Unpaired, state.bar.connection)
        assertEquals(6, state.slide.index)
    }

    @Test
    fun unpairedWithoutAShowGoesBackToConnect() {
        assertEquals(LiveUiState.Unpaired("Notebook Iglesia"), reducer.reduce(SessionState.Unauthorized(HOST, null), 0))
        assertEquals(
            LiveUiState.Unpaired("Notebook Iglesia"),
            reducer.reduce(SessionState.Unauthorized(HOST, state("state-waiting-show.json")), 0),
        )
    }

    @Test
    fun incompatibleAndReinstalledHaveTheirScreens() {
        assertEquals(
            LiveUiState.Incompatible(updateHost = true),
            reducer.reduce(SessionState.Incompatible(HOST, hostIsOlder = true), 0),
        )
        assertEquals(
            LiveUiState.Incompatible(updateHost = false),
            reducer.reduce(SessionState.Incompatible(HOST, hostIsOlder = false), 0),
        )
        assertEquals(
            LiveUiState.HostReinstalled("Notebook Iglesia"),
            reducer.reduce(SessionState.HostReinstalled(HOST), 0),
        )
    }

    @Test
    fun elapsedIsFormattedAsMinutesOrHours() {
        assertEquals("0:00", formatElapsed(-5_000))
        assertEquals("0:59", formatElapsed(59_999))
        assertEquals("32:15", formatElapsed((32 * 60 + 15) * 1_000L))
        assertEquals("1:05:09", formatElapsed((3_600 + 5 * 60 + 9) * 1_000L))
    }

    private fun slides(state: LiveUiState): LiveUiState.Slides = state as LiveUiState.Slides

    private fun slides(session: SessionState): LiveUiState.Slides = slides(reducer.reduce(session, 0))

    private fun live(
        snapshot: StateSnapshot,
        lastEventMillis: Long = 0,
    ): SessionState.Live =
        SessionState.Live(HOST, Endpoint("192.168.0.23", 47900), snapshot, lastEventMillis, clockOffsetMillis = 0)

    private fun state(name: String): StateSnapshot = Fixtures.state(name)

    private fun withStatus(
        snapshot: StateSnapshot,
        status: ShowStatus,
    ): StateSnapshot = snapshot.copy(show = snapshot.show?.copy(status = status))

    private companion object {
        val HOST = PairedHost("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", listOf("192.168.0.23"), 47900, "atk_token")
    }
}
