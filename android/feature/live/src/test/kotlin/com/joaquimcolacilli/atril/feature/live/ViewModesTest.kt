package com.joaquimcolacilli.atril.feature.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ViewModesTest {
    private val start = ViewState.from(PanelLayout.Default)

    @Test
    fun startsAtEvenMarkedOnTheFullPanel() {
        assertEquals(PanelWeights(1f, 1f), start.weights())
        assertEquals(PanelSize.Even, start.marked(ViewPanel.Full))
        assertNull(start.marked(ViewPanel.Screen))
    }

    @Test
    fun enlargesThePanelWhoseSelectorWasTouched() {
        assertEquals(PanelWeights(7f, 3f), start.choose(ViewPanel.Screen, ViewMode.Large).weights())
        assertEquals(PanelWeights(3f, 7f), start.choose(ViewPanel.Full, ViewMode.Large).weights())
    }

    @Test
    fun marksOnlyTheSelectorTouchedLast() {
        val state = start.choose(ViewPanel.Full, ViewMode.Large).choose(ViewPanel.Screen, ViewMode.Even)

        assertEquals(PanelSize.Even, state.marked(ViewPanel.Screen))
        assertNull(state.marked(ViewPanel.Full))
    }

    @Test
    fun expandsOnePanelAndGoesBackToThePreviousModeWithSalir() {
        val before = start.choose(ViewPanel.Full, ViewMode.Large)
        val expanded = before.choose(ViewPanel.Screen, ViewMode.Expanded)

        assertEquals(ViewPanel.Screen, expanded.expandedPanel)
        assertNull(expanded.marked(ViewPanel.Screen))
        assertNull(expanded.marked(ViewPanel.Full))
        assertEquals(before, expanded.exitExpanded())
    }

    @Test
    fun leavesTheExpandedViewStraightToEvenOrLargeOfThatPanel() {
        val expanded = start.choose(ViewPanel.Full, ViewMode.Expanded)

        assertEquals(
            ViewState.from(PanelLayout(ViewPanel.Full, PanelSize.Even)),
            expanded.choose(ViewPanel.Full, ViewMode.Even),
        )
        assertEquals(
            ViewState.from(PanelLayout(ViewPanel.Full, PanelSize.Large)),
            expanded.choose(ViewPanel.Full, ViewMode.Large),
        )
    }

    @Test
    fun keepsTheLayoutOfThePreviousModeUnderneathTheExpandedView() {
        val expanded = start.choose(ViewPanel.Screen, ViewMode.Large).choose(ViewPanel.Full, ViewMode.Expanded)

        assertEquals(PanelWeights(7f, 3f), expanded.weights())
    }

    @Test
    fun savesThePanelAndTheSizeNeverTheExpandedView() {
        val large = start.choose(ViewPanel.Screen, ViewMode.Large)

        assertEquals(PanelLayout(ViewPanel.Screen, PanelSize.Large), large.settled)
        assertEquals(
            PanelLayout(ViewPanel.Screen, PanelSize.Large),
            large.choose(ViewPanel.Full, ViewMode.Expanded).settled,
        )
    }

    @Test
    fun readsBackWhatItStoredAndIgnoresAnythingElse() {
        val layout = PanelLayout(ViewPanel.Screen, PanelSize.Large)

        assertEquals(layout, PanelLayout.read(layout.panel.stored, layout.size.stored))
        assertNull(PanelLayout.read(null, null))
        assertNull(PanelLayout.read("full", "expanded"))
        assertNull(PanelLayout.read("otra", "cosa"))
    }
}
