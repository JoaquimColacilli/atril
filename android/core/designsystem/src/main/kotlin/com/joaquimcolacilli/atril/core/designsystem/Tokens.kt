package com.joaquimcolacilli.atril.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Immutable
data class AtrilColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val outline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val brand: Color,
    val live: Color,
    val warning: Color,
    val danger: Color,
) {
    companion object {
        val Default =
            AtrilColors(
                background = Color(0xFF0A0A0B),
                surface = Color(0xFF141416),
                surfaceRaised = Color(0xFF1C1C1F),
                outline = Color(0xFF2A2A2E),
                textPrimary = Color(0xFFF4F4F5),
                textSecondary = Color(0xFFA1A1AA),
                brand = Color(0xFFF2B544),
                live = Color(0xFF34D399),
                warning = Color(0xFFFBBF24),
                danger = Color(0xFFF87171),
            )
    }
}

val AtkinsonHyperlegibleNext =
    FontFamily(
        Font(R.font.atkinson_hyperlegible_next_regular, FontWeight.Normal),
        Font(R.font.atkinson_hyperlegible_next_medium, FontWeight.Medium),
        Font(R.font.atkinson_hyperlegible_next_semibold, FontWeight.SemiBold),
        Font(R.font.atkinson_hyperlegible_next_bold, FontWeight.Bold),
    )

private const val TABULAR = "tnum"

@Immutable
data class LiveMetrics(
    val clock: TextStyle,
    val counter: TextStyle,
    val label: TextStyle,
    val chip: TextStyle,
    val notice: TextStyle,
    val slideNumber: TextStyle,
    val notesDefaultSp: Int,
    val notesMinSp: Int,
    val notesMaxSp: Int,
    val margin: Dp,
    val slideRadius: Dp,
) {
    fun clampNotes(sp: Int?): Int = (sp ?: notesDefaultSp).coerceIn(notesMinSp, notesMaxSp)

    companion object {
        const val NOTES_STEP_SP = 2
        const val NOTES_EFFECTIVE_MAX_SP = 64
        const val NOTES_LINE_HEIGHT = 1.4f

        val Tablet =
            LiveMetrics(
                clock = style(32, FontWeight.SemiBold, tabular = true),
                counter = style(28, FontWeight.SemiBold, tabular = true),
                label = style(14, FontWeight.Bold).copy(letterSpacing = 0.08.em),
                chip = style(18, FontWeight.SemiBold),
                notice = style(28, FontWeight.SemiBold),
                slideNumber = style(96, FontWeight.SemiBold, tabular = true),
                notesDefaultSp = 24,
                notesMinSp = 20,
                notesMaxSp = 64,
                margin = 24.dp,
                slideRadius = 16.dp,
            )

        val Phone =
            LiveMetrics(
                clock = style(22, FontWeight.SemiBold, tabular = true),
                counter = style(20, FontWeight.SemiBold, tabular = true),
                label = style(12, FontWeight.Bold).copy(letterSpacing = 0.08.em),
                chip = style(16, FontWeight.SemiBold),
                notice = style(22, FontWeight.SemiBold),
                slideNumber = style(64, FontWeight.SemiBold, tabular = true),
                notesDefaultSp = 20,
                notesMinSp = 14,
                notesMaxSp = 36,
                margin = 16.dp,
                slideRadius = 12.dp,
            )

        private fun style(
            sp: Int,
            weight: FontWeight,
            tabular: Boolean = false,
        ) = TextStyle(
            fontFamily = AtkinsonHyperlegibleNext,
            fontWeight = weight,
            fontSize = sp.sp,
            lineHeight = (sp * 1.25f).sp,
            fontFeatureSettings = if (tabular) TABULAR else null,
        )
    }
}
