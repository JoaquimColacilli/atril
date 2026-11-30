package com.joaquimcolacilli.atril.feature.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomStateTest {
    private fun ZoomState.times(
        count: Int,
        step: (ZoomState) -> ZoomState,
    ): ZoomState = (1..count).fold(this) { current, _ -> step(current) }

    @Test
    fun startsAtOneCenteredAndGoesUpToThreeInSteps() {
        assertEquals(ZoomState(0, 0.5f, 0.5f), ZoomState.None)
        val scales = (1..5).map { count -> ZoomState.None.times(count) { it.zoomIn() }.scale }

        assertEquals(listOf(1.5f, 2f, 2.5f, 3f, 3f), scales)
    }

    @Test
    fun zoomsOutToOneAndCentersTheViewAgain() {
        val moved = ZoomState.None.times(2) { it.zoomIn() }.pan(PanDirection.Right)

        assertEquals(ZoomState.None, moved.zoomOut().zoomOut())
        assertEquals(ZoomState.None, ZoomState.None.zoomOut())
    }

    @Test
    fun movesAFifthOfWhatIsVisibleWithEachArrow() {
        val double = ZoomState.None.times(2) { it.zoomIn() }

        assertEquals(0.6f, double.pan(PanDirection.Right).x, DELTA)
        assertEquals(0.6f, double.pan(PanDirection.Down).y, DELTA)
        assertEquals(0.4f, double.pan(PanDirection.Left).x, DELTA)
        assertEquals(0.4f, double.pan(PanDirection.Up).y, DELTA)
    }

    @Test
    fun stopsAtTheEdgesOfTheSlide() {
        val edge = ZoomState.None.times(2) { it.zoomIn() }.times(5) { it.pan(PanDirection.Right) }

        assertEquals(0.75f, edge.x, DELTA)
        assertFalse(edge.canPan(PanDirection.Right))
        assertTrue(edge.canPan(PanDirection.Left))
    }

    @Test
    fun doesNotMoveAtOne() {
        assertEquals(ZoomState.None, ZoomState.None.pan(PanDirection.Right))
        assertFalse(ZoomState.None.canPan(PanDirection.Down))
    }

    @Test
    fun keepsTheViewInsideTheSlideWhenTheLevelChanges() {
        val corner = ZoomState.None.times(2) { it.zoomIn() }.times(5) { it.pan(PanDirection.Right) }

        assertEquals(1f - 1f / 3f, corner.zoomOut().x, DELTA)
        assertEquals(0.75f, corner.zoomIn().x, DELTA)
    }

    @Test
    fun keepsTheLevelOnANewSlideAndGoesBackToTheTopCenter() {
        val moved =
            ZoomState.None
                .times(2) { it.zoomIn() }
                .pan(PanDirection.Right)
                .pan(PanDirection.Down)
        val next = moved.slideChanged()

        assertEquals(moved.step, next.step)
        assertEquals(0.5f, next.x, DELTA)
        assertEquals(0.25f, next.y, DELTA)
        assertEquals(ZoomState.None, ZoomState.None.slideChanged())
    }

    @Test
    fun runsEachButtonThroughOneAction() {
        val double = ZoomState.None.apply(ZoomAction.In).apply(ZoomAction.In)

        assertEquals(2f, double.scale)
        assertEquals(double.zoomOut(), double.apply(ZoomAction.Out))
        assertEquals(double.pan(PanDirection.Down), double.apply(ZoomAction.Pan(PanDirection.Down)))
        assertEquals(ZoomState.None, double.apply(ZoomAction.Reset))
        assertEquals(double.slideChanged(), double.apply(ZoomAction.SlideChanged))
    }

    private companion object {
        const val DELTA = 0.0001f
    }
}
