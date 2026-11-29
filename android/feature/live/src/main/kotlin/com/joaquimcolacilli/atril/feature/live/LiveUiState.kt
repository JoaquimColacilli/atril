package com.joaquimcolacilli.atril.feature.live

import androidx.compose.runtime.Immutable

@Immutable
sealed interface LiveUiState {
    data object Loading : LiveUiState

    data class Connecting(
        val hostName: String,
    ) : LiveUiState

    data class NotFound(
        val hostName: String,
    ) : LiveUiState

    data class HostReinstalled(
        val hostName: String,
    ) : LiveUiState

    data class Incompatible(
        val updateHost: Boolean,
    ) : LiveUiState

    data class Unpaired(
        val hostName: String,
    ) : LiveUiState

    data class Waiting(
        val bar: TopBar,
        val reason: WaitReason,
        val title: String?,
    ) : LiveUiState

    data class Slides(
        val bar: TopBar,
        val slide: SlideContent,
        val source: SlideSource,
    ) : LiveUiState
}

@Immutable
data class SlideSource(
    val hostId: String,
    val baseUrl: String,
    val token: String,
)

@Immutable
data class TopBar(
    val hostName: String,
    val connection: Connection,
    val startedAtHostMillis: Long?,
    val clockOffsetMillis: Long,
)

enum class WaitReason { PowerPoint, Show }

@Immutable
sealed interface Connection {
    data object Live : Connection

    data object Unstable : Connection

    data class Reconnecting(
        val notice: ReconnectNotice?,
    ) : Connection

    data object Unpaired : Connection
}

enum class ReconnectNotice { Trying, StillTrying }

@Immutable
data class SlideContent(
    val presentationId: String,
    val aspectRatio: Float,
    val index: Int,
    val image: String?,
    val position: Int?,
    val total: Int,
    val clicksRemaining: Int,
    val notes: String,
    val next: NextContent,
    val projection: Projection,
    val paused: Boolean,
    val hidden: Boolean,
    val powerPointBusy: Boolean,
    val ended: EndReason?,
    val live: LiveView,
)

@Immutable
sealed interface LiveView {
    data class Capture(
        val path: String,
    ) : LiveView

    data object Unavailable : LiveView

    data object Black : LiveView

    data object White : LiveView
}

@Immutable
sealed interface NextContent {
    data class Slide(
        val index: Int,
        val image: String?,
    ) : NextContent

    data object Last : NextContent
}

enum class Projection { Normal, Black, White }

enum class EndReason { ShowEnded, PowerPointClosed }

fun formatElapsed(millis: Long): String {
    val seconds = millis.coerceAtLeast(0) / 1_000
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val rest = seconds % 60
    return if (hours > 0) {
        "$hours:${minutes.twoDigits()}:${rest.twoDigits()}"
    } else {
        "$minutes:${rest.twoDigits()}"
    }
}

private fun Long.twoDigits(): String = toString().padStart(2, '0')
