package com.joaquimcolacilli.atril.feature.live

import com.joaquimcolacilli.atril.feature.live.LayoutSpec.CONTROLS_GAP
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.MIN_FRAME
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.NEXT_LABEL
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.NEXT_MIN
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.NOTES_LABEL
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.NOTES_MIN
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.PANE_GAP
import com.joaquimcolacilli.atril.feature.live.LayoutSpec.SECTION_GAP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class SlideLayoutTest {
    private data class Mode(
        val name: String,
        val weights: PanelWeights,
        val info: ViewPanel,
    )

    private data class Case(
        val width: Float,
        val height: Float,
        val ratio: Float,
        val mode: Mode,
    ) {
        override fun toString(): String = "${width.toInt()}x${height.toInt()} ${"%.2f".format(ratio)} ${mode.name}"
    }

    private val tablets = listOf(1280f to 800f, 800f to 1280f, 1352f to 845f, 1024f to 768f, 1194f to 834f)
    private val ratios = listOf(4f / 3f, 16f / 9f)
    private val modes =
        listOf(
            Mode("50/50", PanelWeights(1f, 1f), ViewPanel.Screen),
            Mode("70/30 desde EN PANTALLA", PanelWeights(7f, 3f), ViewPanel.Full),
            Mode("70/30 desde COMPLETA", PanelWeights(3f, 7f), ViewPanel.Screen),
        )
    private val cases =
        tablets.flatMap { (width, height) ->
            ratios.flatMap { ratio -> modes.map { mode -> Case(width - 48f, height - 168f, ratio, mode) } }
        }

    private fun input(
        case: Case,
        header: (ViewPanel, Float) -> Float = { _, _ -> HEADER },
    ) = SlideLayoutInput(case.width, case.height, case.ratio, case.mode.weights, COUNTER, header)

    private fun infoBottom(layout: SlideLayout): Float {
        val controls = LayoutSpec.controls(layout.controls)
        val row =
            if (layout.beside) {
                max(layout.next.height, controls.height)
            } else {
                layout.next.height + CONTROLS_GAP + controls.height
            }
        return layout.infoBox.y + COUNTER + SECTION_GAP + NEXT_LABEL + row
    }

    @Test
    fun fitsEveryTabletRatioAndMode() {
        for (case in cases) {
            val layout = slideLayout(input(case))
            val notesPanel = if (case.mode.info == ViewPanel.Screen) ViewPanel.Full else ViewPanel.Screen

            assertEquals("$case: info", case.mode.info, layout.info)
            for (panel in ViewPanel.entries) {
                val frame = layout.frames[panel]
                val pane = layout.panes[panel]
                assertTrue("$case: proporción", abs(frame.width / frame.height - case.ratio) < 0.02f)
                assertEquals("$case: debajo del encabezado", HEADER, frame.y)
                assertTrue("$case: adentro del panel", frame.x >= pane.x - 0.5f && frame.right <= pane.right + 0.5f)
            }
            assertTrue("$case: entra todo", infoBottom(layout) <= case.height + 0.5f)
            assertTrue("$case: SIGUE de 120", layout.next.height >= NEXT_MIN - 0.5f)
            assertTrue(
                "$case: SIGUE con la proporción",
                abs(layout.next.width / layout.next.height - case.ratio) < 0.02f,
            )
            assertTrue("$case: lugar para las notas", layout.notesBox.height >= NOTES_LABEL + NOTES_MIN - 0.5f)
            assertEquals("$case: notas bajo su panel", layout.panes[notesPanel].x, layout.notesBox.x)
            assertEquals("$case: contador bajo su panel", layout.panes[case.mode.info].x, layout.infoBox.x)
            val controls = LayoutSpec.controls(layout.controls)
            val used =
                if (layout.beside) {
                    layout.next.width + PANE_GAP + controls.width
                } else {
                    max(
                        layout.next.width,
                        controls.width,
                    )
                }
            assertTrue("$case: SIGUE y el zoom entran a lo ancho", used <= layout.infoBox.width + 0.5f)
            assertTrue("$case: la tablet no necesita scroll", layout.fits)
        }
    }

    @Test
    fun makesTheSlidesAsBigAsItCan() {
        for (case in cases) {
            val layout = slideLayout(input(case))
            val notesPanel = if (case.mode.info == ViewPanel.Screen) ViewPanel.Full else ViewPanel.Screen
            val even = case.mode.weights.screen == case.mode.weights.full

            fun widthBound(panel: ViewPanel) = layout.panes[panel].width - layout.frames[panel].width < case.ratio + 1f
            val infoFull = case.height - infoBottom(layout) < 1.5f
            val notesAtMinimum = layout.notesBox.height - (NOTES_LABEL + NOTES_MIN) < 1.5f

            assertTrue("$case: panel del contador", widthBound(case.mode.info) || infoFull || (even && notesAtMinimum))
            assertTrue("$case: panel de las notas", widthBound(notesPanel) || notesAtMinimum || (even && infoFull))
        }
    }

    @Test
    fun keepsBothSlidesTheSameSizeInEvenMode() {
        val layout = slideLayout(input(Case(976f, 600f, 4f / 3f, modes[0])))

        assertEquals(layout.frames.screen.width, layout.frames.full.width)
        assertEquals(layout.frames.screen.height, layout.frames.full.height)
    }

    @Test
    fun shrinksTheSlidesJustEnoughWhenTheHeightIsShort() {
        val case = Case(1232f, 632f, 16f / 9f, modes[0])
        val layout = slideLayout(input(case))

        assertTrue(layout.frames.screen.width < layout.panes.screen.width - 1f)
        assertTrue(case.height - infoBottom(layout) < 1.5f)
    }

    @Test
    fun leavesRoomForAPaneHeaderThatWraps() {
        val case = Case(752f, 1112f, 4f / 3f, modes[2])
        val layout = slideLayout(input(case) { panel, _ -> if (panel == ViewPanel.Screen) WRAPPED else HEADER })

        assertEquals(WRAPPED, layout.frames.screen.y)
        assertEquals(HEADER, layout.frames.full.y)
        assertEquals(WRAPPED + layout.frames.screen.height + SECTION_GAP, layout.infoBox.y)
        assertTrue(infoBottom(layout) <= case.height + 0.5f)
    }

    @Test
    fun asksForEachHeaderWithTheWidthOfItsColumn() {
        val asked = mutableMapOf<ViewPanel, Float>()
        val layout =
            slideLayout(
                input(Case(1232f, 632f, 16f / 9f, modes[1])) { panel, width ->
                    asked[panel] = width
                    HEADER
                },
            )

        assertEquals(layout.panes.screen.width, asked[ViewPanel.Screen])
        assertEquals(layout.panes.full.width, asked[ViewPanel.Full])
    }

    @Test
    fun putsSigueAndTheZoomControlsSideBySideOnlyWhenTheyFit() {
        val even = slideLayout(input(Case(1232f, 632f, 16f / 9f, modes[0])))
        val portrait = slideLayout(input(Case(752f, 1112f, 16f / 9f, modes[2])))
        val narrow = slideLayout(input(Case(1232f, 632f, 16f / 9f, modes[2])))

        assertEquals(true to ControlsShape.Row, even.beside to even.controls)
        assertEquals(false to ControlsShape.Stack, portrait.beside to portrait.controls)
        assertEquals(false to ControlsShape.Row, narrow.beside to narrow.controls)
    }

    @Test
    fun givesTheRoomOfAHiddenSigueOrHiddenNotesToTheSlides() {
        val case = Case(1232f, 632f, 16f / 9f, modes[2])
        val shown = slideLayout(input(case))
        val noNext = slideLayout(input(case).copy(showNext = false))
        val noNotes = slideLayout(input(case).copy(showNotes = false))

        assertTrue(noNext.frames.screen.height > shown.frames.screen.height)
        assertEquals(0f, noNext.next.height)
        assertTrue(noNotes.frames.full.height >= shown.frames.full.height)
        assertTrue(noNotes.frames.full.height > case.height - HEADER - SECTION_GAP - NOTES_LABEL - NOTES_MIN)
    }

    @Test
    fun saysItDoesNotFitWhenASlideWouldBeTooSmall() {
        val small = slideLayout(input(Case(912f, 432f, 4f / 3f, modes[1])))

        assertTrue(small.frames.full.height < MIN_FRAME)
        assertFalse(small.fits)
    }

    private companion object {
        const val HEADER = 54f
        const val WRAPPED = 84f
        const val COUNTER = 72f
    }
}
