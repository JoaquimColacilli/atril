package com.joaquimcolacilli.atril.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class TokenContrastTest {
    private val colors = AtrilColors.Default
    private val surfaces = listOf(colors.background, colors.surface, colors.surfaceRaised)

    @Test
    fun primaryTextIsAaaOnEverySurface() {
        surfaces.forEach { surface -> assertAtLeast(7.0, colors.textPrimary, surface) }
    }

    @Test
    fun secondaryTextIsAaOnEverySurface() {
        surfaces.forEach { surface -> assertAtLeast(4.5, colors.textSecondary, surface) }
    }

    @Test
    fun primaryButtonTextIsAaaOnTheBrand() {
        assertAtLeast(7.0, colors.background, colors.brand)
    }

    @Test
    fun statusColorsStandOutFromTheBackground() {
        listOf(colors.brand, colors.live, colors.warning, colors.danger).forEach { color ->
            assertAtLeast(7.0, color, colors.background)
            assertAtLeast(3.0, color, colors.surfaceRaised)
        }
    }

    private fun assertAtLeast(
        expected: Double,
        foreground: Color,
        background: Color,
    ) {
        val ratio = contrast(foreground, background)
        assertTrue("$foreground on $background is $ratio", ratio >= expected)
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double = if (value <= 0.04045f) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
