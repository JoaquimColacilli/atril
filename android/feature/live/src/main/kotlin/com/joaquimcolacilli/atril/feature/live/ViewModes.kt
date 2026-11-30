package com.joaquimcolacilli.atril.feature.live

import androidx.compose.runtime.Immutable

enum class ViewPanel(
    val stored: String,
) {
    Screen("screen"),
    Full("full"),
}

enum class PanelSize(
    val stored: String,
) {
    Even("even"),
    Large("large"),
}

enum class ViewMode {
    Even,
    Large,
    Expanded,
}

@Immutable
data class PanelLayout(
    val panel: ViewPanel,
    val size: PanelSize,
) {
    companion object {
        val Default = PanelLayout(ViewPanel.Full, PanelSize.Even)

        fun read(
            panel: String?,
            size: String?,
        ): PanelLayout? {
            val storedPanel = ViewPanel.entries.firstOrNull { it.stored == panel } ?: return null
            val storedSize = PanelSize.entries.firstOrNull { it.stored == size } ?: return null
            return PanelLayout(storedPanel, storedSize)
        }
    }
}

@Immutable
data class PanelWeights(
    val screen: Float,
    val full: Float,
)

@Immutable
data class ViewState(
    val panel: ViewPanel,
    val mode: ViewMode,
    val previous: PanelLayout?,
) {
    val settled: PanelLayout
        get() =
            when (mode) {
                ViewMode.Expanded -> previous ?: PanelLayout.Default
                ViewMode.Even -> PanelLayout(panel, PanelSize.Even)
                ViewMode.Large -> PanelLayout(panel, PanelSize.Large)
            }

    val expandedPanel: ViewPanel?
        get() = if (mode == ViewMode.Expanded) panel else null

    fun choose(
        panel: ViewPanel,
        mode: ViewMode,
    ): ViewState =
        when (mode) {
            ViewMode.Expanded -> ViewState(panel, ViewMode.Expanded, settled)
            ViewMode.Even -> from(PanelLayout(panel, PanelSize.Even))
            ViewMode.Large -> from(PanelLayout(panel, PanelSize.Large))
        }

    fun exitExpanded(): ViewState = if (mode == ViewMode.Expanded) from(settled) else this

    fun marked(panel: ViewPanel): PanelSize? =
        if (mode != ViewMode.Expanded &&
            this.panel == panel
        ) {
            settled.size
        } else {
            null
        }

    fun weights(): PanelWeights {
        val layout = settled
        return when {
            layout.size == PanelSize.Even -> PanelWeights(EVEN, EVEN)
            layout.panel == ViewPanel.Screen -> PanelWeights(LARGE, SMALL)
            else -> PanelWeights(SMALL, LARGE)
        }
    }

    companion object {
        val Default = from(PanelLayout.Default)

        fun from(layout: PanelLayout): ViewState =
            ViewState(
                layout.panel,
                if (layout.size == PanelSize.Even) ViewMode.Even else ViewMode.Large,
                null,
            )

        private const val EVEN = 1f
        private const val LARGE = 7f
        private const val SMALL = 3f
    }
}
